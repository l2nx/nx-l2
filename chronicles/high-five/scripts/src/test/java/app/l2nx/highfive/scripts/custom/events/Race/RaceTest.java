/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.Race;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.movement.TeleportStarted;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
class RaceTest {
    private static final String NAME = "Race";
    private static final int START = 900_103;
    private static final int FINISH = 900_104;
    private static final int FROG = 6_201;
    private static final Location PLACE_OF_START = new Location(18_429, 145_861, -3_090, 35_000);
    private static final Location CATACOMB = new Location(39_177, 144_345, -3_650);
    private static final Duration SIGN_UP = Duration.ofMinutes(5);
    private static final Duration LONGEST_RACE = Duration.ofMinutes(10);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Casting casting = mock(Casting.class);
    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final EventStarts starts = new EventStarts();
    private final List<Location> places = new ArrayList<>();
    private final Map<Integer, WorldObject> world = new HashMap<>();
    private final List<AutoCloseable> bound = new ArrayList<>();
    private int drawn;
    private MockedStatic<Radar> radar;
    private MockedStatic<Items> items;
    private ScriptPlay play;
    private Player racer;

    private final class Dice implements RandomGenerator {
        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int nextInt(int bound) {
            assertThat(drawn).isLessThan(bound);
            return drawn;
        }
    }

    @BeforeEach
    void begin() {
        bound.add(FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), Dice::new));
        final MockedStatic<World> objects = mocked(World.class);
        objects.when(() -> World.findObject(anyInt())).thenAnswer(call -> world.get(call.<Integer>getArgument(0)));
        objects.when(() -> World.getPlayer(anyInt()))
                .thenAnswer(call -> world.get(call.<Integer>getArgument(0)) instanceof Player found ? found : null);
        radar = mocked(Radar.class);
        items = mocked(Items.class);
        play = new ScriptPlay(new Race(casting, starts, movements, spawns, speech, ScriptPlay.timers()));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            final int handle = npc.getId();
            when(npc.getName()).thenReturn(handle == START ? "Start" : "Finish");
            places.add(call.getArgument(1));
            world.put(handle, npc);
            return npc;
        });
        when(spawns.find(anyInt())).thenAnswer(call -> world.get(call.<Integer>getArgument(0)));
        doAnswer(call -> world.remove(call.<Npc>getArgument(0).getObjectId()))
                .when(spawns)
                .despawn(any());
        racer = player(1);
        play.start();
        start();
    }

    @AfterEach
    void tearDown() throws Exception {
        play.close();
        for (AutoCloseable one : bound) {
            one.close();
        }
    }

    private <T> MockedStatic<T> mocked(Class<T> type) {
        final MockedStatic<T> mock = mockStatic(type);
        bound.add(mock);
        return mock;
    }

    private void start() {
        WorldLoopExtension.runInPass(() -> assertThat(starts.begin(NAME)).isNull());
    }

    private boolean cancel() {
        return WorldLoopExtension.callInPass(() -> starts.cancel(NAME));
    }

    /** Right beside the place of Start, in the reflection 7. */
    private Player player(int handle) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.getInstanceId()).thenReturn(7);
        when(player.isInsideRadius2D(PLACE_OF_START, 500)).thenReturn(true);
        world.put(handle, player);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        return player;
    }

    /** Under the same number and as a new object, as after each entry into the game. */
    private Player comesBack(Player player) {
        final int handle = player.getObjectId();
        leaves(player);
        return player(handle);
    }

    private void leaves(Player player) {
        world.remove(player.getObjectId());
        WorldLoopExtension.runInPass(() -> Lives.end(player));
    }

    private Npc npc(int npcId) {
        return (Npc) world.get(npcId);
    }

    private void signUp(Player player) {
        play.click(player, npc(START), "signup");
    }

    private void startTheRaceTo(int finish) {
        drawn = finish;
        play.pass(SIGN_UP);
        drawn = 0;
    }

    private void wearsTheShape(Player player, int shape) {
        when(casting.levelOn(player, shape)).thenReturn(1);
    }

    private List<ServerLineShown> lines() {
        final ArgumentCaptor<ServerLineShown> lines = ArgumentCaptor.forClass(ServerLineShown.class);
        verify(speech, atLeast(0)).announce(lines.capture());
        return lines.getAllValues();
    }

    private static ServerLineShown line(ScriptText text) {
        return ServerLineShown.announcing(text).text(ScriptText.NAME_OF_RACE).build();
    }

    private static ServerLineShown said(ScriptText text) {
        return ServerLineShown.saying(ChatType.BATTLEFIELD, "Start", text).build();
    }

    private void assertBroughtBack(Player player) {
        verify(casting, atLeast(1)).endTransformation(player);
        verify(movements).teleportNear(player, new Location(18_429, 145_861, -3_090, 0, 7));
    }

    @Nested
    class SignUp {
        @Test
        void begin_shouldBringStart_andCallForRacers() {
            assertThat(places).containsExactly(PLACE_OF_START);
            assertThat(lines())
                    .containsExactly(ServerLineShown.announcing(ScriptText.RACE_REGISTRATION)
                            .number(5)
                            .build());
        }

        @Test
        void signUp_shouldPutThePlayerOnTheList_once() {
            play.firstTalk(racer, npc(START));
            signUp(racer);
            signUp(racer);
            play.firstTalk(racer, npc(START));

            assertThat(play.pagesOf(racer))
                    .containsExactly("900103-0.htm", "900103-signup.htm", "900103-onlist.htm", "900103-1.htm");
        }

        @Test
        void quit_shouldTakeThePlayerOffTheList() {
            signUp(racer);

            play.click(racer, npc(START), "quit");
            play.firstTalk(racer, npc(START));

            verify(casting).endTransformation(racer);
            assertThat(play.pagesOf(racer)).endsWith("900103-quit.htm", "900103-0.htm");
        }

        /** Only at the start they have to be there. */
        @Test
        void whoIsCarriedOffBeforeTheStart_shouldStayOnTheList() {
            signUp(racer);

            play.happens(new TeleportStarted(racer));
            play.firstTalk(racer, npc(START));

            assertThat(play.pagesOf(racer)).endsWith("900103-1.htm");
            verify(casting, never()).endTransformation(any());
        }

        @Test
        void cancel_shouldLeaveEverybodyWhereTheyAre_beforeTheStart() {
            signUp(racer);

            assertThat(cancel()).isTrue();

            verify(movements, never()).teleportNear(any(), any());
            verify(casting, never()).endTransformation(any());
        }

        @Test
        void race_shouldBeCalledOff_whenNobodyOfTheListIsInTheGame() {
            signUp(racer);
            world.remove(1);

            play.pass(SIGN_UP);

            assertThat(lines()).endsWith(line(ScriptText.EVENT_LACKS_PARTICIPANTS), line(ScriptText.EVENT_OVER));
            assertThat(world).isEmpty();
            assertThat(cancel()).isFalse();
        }

        @Test
        void whoComesBack_shouldBeOnNoList_andSignUpAgain() {
            signUp(racer);
            final Player back = comesBack(racer);

            play.firstTalk(back, npc(START));
            signUp(back);

            assertThat(play.pagesOf(back)).containsExactly("900103-0.htm", "900103-signup.htm");
            startTheRaceTo(0);
            verify(back).tell(said(ScriptText.RACE_FINISH_AT_CATACOMB));
        }

        @Test
        void whoComesBack_shouldNotRace_withoutSigningUpAgain() {
            signUp(racer);
            final Player other = player(2);
            signUp(other);
            final Player back = comesBack(racer);

            startTheRaceTo(0);

            verify(other).tell(said(ScriptText.RACE_FINISH_AT_CATACOMB));
            verify(casting, never()).strike(eq(back), any(), any(), any());
        }
    }

    @Nested
    class TheStart {
        @ParameterizedTest(name = "to {1}")
        @CsvSource({
            "0, RACE_FINISH_AT_CATACOMB, 39177, 144345, -3650",
            "1, RACE_FINISH_AT_BRIDGE, 22294, 155892, -2950",
            "2, RACE_FINISH_AT_VILLAGE, 16537, 169937, -3500",
            "3, RACE_FINISH_AT_FORT, 7644, 150898, -2890"
        })
        void start_shouldSendTheRacersToTheFinish(int finish, ScriptText where, int x, int y, int z) {
            signUp(racer);

            startTheRaceTo(finish);

            assertThat(places).endsWith(new Location(x, y, z));
            assertThat(lines()).endsWith(ServerLineShown.announcement(ScriptText.RACE_STARTED));
            verify(racer).tell(said(where));
            radar.verify(() -> Radar.mark(racer, x, y, z));
            play.click(racer, npc(START), "showfinish");
            radar.verify(() -> Radar.mark(racer, x, y, z), times(2));
        }

        @Test
        void start_shouldGiveTheShape_andTakeWhatMakesFaster() {
            signUp(racer);

            startTheRaceTo(0);

            final InOrder order = inOrder(casting);
            order.verify(casting).endKind(racer, AbnormalType.SPEED_UP);
            order.verify(casting).end(racer, new SkillHolder(268, 1));
            order.verify(casting).end(racer, new SkillHolder(298, 1));
            order.verify(casting).strike(racer, racer, new SkillHolder(FROG, 1), LONGEST_RACE);
            verify(casting, never()).endTransformation(any());
        }

        @ParameterizedTest(name = "in a stance: {0}")
        @ValueSource(booleans = {true, false})
        void start_shouldEndTheShapeThePlayerHasAlready(boolean stance) {
            signUp(racer);
            final Transform transform = mock(Transform.class);
            when(transform.isStance()).thenReturn(stance);
            WorldLoopExtension.runInPass(() -> Shapes.set(racer, transform));

            startTheRaceTo(0);

            final InOrder order = inOrder(casting);
            order.verify(casting).endTransformation(racer);
            order.verify(casting).strike(racer, racer, new SkillHolder(FROG, 1), LONGEST_RACE);
        }

        @Test
        void start_shouldLetWhoSitsGetUp() {
            final Player stands = player(2);
            signUp(racer);
            signUp(stands);
            final MockedStatic<Postures> postures = mocked(Postures.class);
            mocked(Seats.class).when(() -> Seats.isSitting(racer)).thenReturn(true);

            startTheRaceTo(0);

            postures.verify(() -> Postures.standUp(racer));
            postures.verify(() -> Postures.standUp(stands), never());
        }

        @Test
        void start_shouldLeaveOut_whoIsTooFarAway() {
            final Player near = player(2);
            signUp(near);
            signUp(racer);
            when(racer.isInsideRadius2D(PLACE_OF_START, 500)).thenReturn(false);

            startTheRaceTo(0);

            verify(racer).tell(said(ScriptText.RACE_TOO_FAR));
            verify(casting, never()).strike(eq(racer), any(), any(), any());
            play.firstTalk(racer, npc(START));
            play.firstTalk(near, npc(START));
            assertThat(play.pagesOf(racer)).endsWith("900103-started-0.htm");
            assertThat(play.pagesOf(near)).endsWith("900103-started-1.htm");
        }

        @Test
        void start_shouldComeAfterFiveMinutes() {
            signUp(racer);

            play.pass(SIGN_UP.minusMillis(1));
            assertThat(npc(FINISH)).isNull();
            play.pass(Duration.ofMillis(1));

            assertThat(npc(FINISH)).isNotNull();
        }
    }

    @Nested
    class OnTheWay {
        private Player loser;

        @BeforeEach
        void race() {
            loser = player(2);
            signUp(racer);
            signUp(loser);
            startTheRaceTo(0);
        }

        @Test
        void links_shouldGiveAndTakeTheShapeAgain() {
            play.click(racer, npc(START), "untransform");
            verify(casting).endTransformation(racer);

            play.click(racer, npc(START), "transform");
            verify(casting, times(2)).strike(racer, racer, new SkillHolder(FROG, 1), LONGEST_RACE);
        }

        @Test
        void signUp_shouldBeClosed_onceTheRaceHasStarted() {
            final Player late = player(3);

            signUp(late);
            play.firstTalk(late, npc(START));

            assertThat(play.pagesOf(late)).containsExactly("900103-started-0.htm", "900103-started-0.htm");
        }

        @Test
        void transform_shouldBeForRacersOnly() {
            final Player stranger = player(3);

            play.click(stranger, npc(START), "transform");
            play.click(racer, npc(START), "quit");
            play.click(racer, npc(START), "transform");

            verify(casting, never()).strike(eq(stranger), any(), any(), any());
            verify(casting, times(1)).strike(racer, racer, new SkillHolder(FROG, 1), LONGEST_RACE);
            assertThat(play.pagesOf(stranger)).containsExactly("900103-started-0.htm");
            assertThat(play.pagesOf(racer)).endsWith("900103-started-0.htm");
        }

        @Test
        void finish_shouldPayRacersOnly() {
            play.click(racer, npc(START), "quit");
            wearsTheShape(racer, FROG);

            play.click(racer, npc(FINISH), "finish");

            assertThat(play.pagesOf(racer)).endsWith("900104-0.htm");
            items.verifyNoInteractions();
            assertThat(cancel()).isTrue();
        }

        @Test
        void finish_shouldSendAwayWhoHasNoShape() {
            play.click(racer, npc(FINISH), "finish");

            assertThat(play.pagesOf(racer)).endsWith("900104-notrans.htm");
            items.verifyNoInteractions();
            assertThat(cancel()).isTrue();
        }

        @Test
        void finish_shouldKnowWhoIsOnTheList() {
            final Player stranger = player(3);

            play.firstTalk(racer, npc(FINISH));
            play.firstTalk(stranger, npc(FINISH));

            assertThat(play.pagesOf(racer)).endsWith("900104-1.htm");
            assertThat(play.pagesOf(stranger)).containsExactly("900104-0.htm");
        }

        @ParameterizedTest(name = "a draw of {0} gives {2} of {1}")
        @CsvSource({
            "0, 6622, 2",
            "1, 9625, 2",
            "2, 9626, 2",
            "3, 9627, 2",
            "4, 9546, 5",
            "5, 9547, 5",
            "6, 9548, 5",
            "7, 9549, 5",
            "8, 9550, 5",
            "9, 9551, 5",
            "10, 9574, 3",
            "11, 9575, 2",
            "12, 9576, 1"
        })
        void finish_shouldPayTheFirst_andEndTheRace(int draw, int item, int count) {
            final Npc finish = npc(FINISH);
            wearsTheShape(racer, FROG);
            drawn = draw;

            play.click(racer, finish, "finish");

            items.verify(() -> Items.grant(ItemProcessType.REWARD, racer, item, count, finish));
            assertThat(play.pagesOf(racer)).endsWith("900104-winner.htm");
            assertThat(lines())
                    .endsWith(
                            ServerLineShown.announcing(ScriptText.RACE_WINNER)
                                    .player("Player")
                                    .build(),
                            line(ScriptText.EVENT_OVER));
            assertBroughtBack(racer);
            assertBroughtBack(loser);
            assertThat(world.values()).containsExactlyInAnyOrder(racer, loser);
            assertThat(cancel()).isFalse();
        }

        @Test
        void whoIsCarriedOff_shouldBeOutOfTheRace_alsoWithoutTheManagerAtTheStart() {
            when(spawns.find(START)).thenReturn(null);

            play.happens(new TeleportStarted(racer));

            play.firstTalk(racer, npc(FINISH));
            assertThat(play.pagesOf(racer)).endsWith("900104-0.htm");
        }

        /** A racer runs the way. */
        @Test
        void whoIsCarriedOff_shouldBeOutOfTheRace() {
            play.happens(new TeleportStarted(racer));

            verify(racer).tell(said(ScriptText.RACE_LEFT_THE_WAY));
            verify(casting).endTransformation(racer);
            play.firstTalk(racer, npc(FINISH));
            assertThat(play.pagesOf(racer)).endsWith("900104-0.htm");
            cancel();
            verify(movements, never()).teleportNear(eq(racer), any());
            assertBroughtBack(loser);
        }

        @Test
        void whoComesBack_shouldGoOnWithTheRace() {
            final Player back = comesBack(racer);
            wearsTheShape(back, FROG);

            play.firstTalk(back, npc(FINISH));
            play.click(back, npc(FINISH), "finish");

            assertThat(play.pagesOf(back)).containsExactly("900104-1.htm", "900104-winner.htm");
            assertBroughtBack(back);
        }

        /** As any racer whose shape has run out. */
        @Test
        void whoComesBackWithoutTheShape_shouldTakeItAgainAtTheStart() {
            final Player back = comesBack(racer);

            play.click(back, npc(FINISH), "finish");
            play.click(back, npc(START), "transform");

            assertThat(play.pagesOf(back)).containsExactly("900104-notrans.htm");
            verify(casting).strike(back, back, new SkillHolder(FROG, 1), LONGEST_RACE);
        }

        @Test
        void whoIsCarriedOffAfterTheyCameBack_shouldBeOutOfTheRace() {
            final Player back = comesBack(racer);

            play.happens(new TeleportStarted(back));
            play.firstTalk(back, npc(FINISH));

            verify(back).tell(said(ScriptText.RACE_LEFT_THE_WAY));
            assertThat(play.pagesOf(back)).containsExactly("900104-0.htm");
        }

        @Test
        void whoHasQuit_shouldStayOutOfTheRace_whenTheyComeBack() {
            play.click(racer, npc(START), "quit");

            final Player back = comesBack(racer);
            play.firstTalk(back, npc(FINISH));

            assertThat(play.pagesOf(back)).containsExactly("900104-0.htm");
        }

        @Test
        void whoIsAwayWhenTheRaceEnds_shouldNotBeInTheNextOne() {
            leaves(racer);
            cancel();
            start();
            signUp(loser);
            startTheRaceTo(0);

            final Player back = player(1);
            play.firstTalk(back, npc(FINISH));

            assertThat(play.pagesOf(back)).containsExactly("900104-0.htm");
        }

        @Test
        void race_shouldEndAfterTenMinutes_withoutAWinner() {
            play.pass(LONGEST_RACE.minusMillis(1));
            assertThat(npc(FINISH)).isNotNull();
            play.pass(Duration.ofMillis(1));

            assertThat(lines())
                    .endsWith(ServerLineShown.announcement(ScriptText.RACE_NOBODY_WINS), line(ScriptText.EVENT_OVER));
            assertBroughtBack(racer);
            assertBroughtBack(loser);
        }

        @Test
        void cancel_shouldBringBack_onlyWhoIsStillOnTheList() {
            final Player gone = loser;
            world.remove(2);

            assertThat(cancel()).isTrue();

            assertBroughtBack(racer);
            verify(movements, never()).teleportNear(eq(gone), any());
            play.pass(LONGEST_RACE);
            assertThat(lines()).endsWith(line(ScriptText.EVENT_OVER)).hasSize(3);
        }

        @Test
        void end_shouldLeaveWhoFightsWhereTheyAre() {
            when(racer.isInCombat()).thenReturn(true);

            cancel();

            verify(casting).endTransformation(racer);
            verify(movements, never()).teleportNear(eq(racer), any());
            assertBroughtBack(loser);
        }

        @Test
        void begin_shouldBeginWithAnEmptyList() {
            cancel();

            start();
            play.firstTalk(racer, npc(START));

            assertThat(play.pagesOf(racer)).endsWith("900103-0.htm");
        }
    }

    @Nested
    class AWordOfAGameMaster {
        private Player gameMaster;

        @BeforeEach
        void comesIn() {
            gameMaster = player(9);
        }

        private void orders(String order) {
            WorldLoopExtension.runInPass(() -> starts.obey(NAME, gameMaster, order));
        }

        private void isASkill(int number) {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(number);
            when(skill.getLevel()).thenReturn(1);
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(number, 1)).thenReturn(skill);
            mocked(SkillData.class).when(SkillData::getInstance).thenReturn(skills);
        }

        @ParameterizedTest
        @ValueSource(ints = {6201, 6202, 6203, 8247, 8262, 21171})
        void skill_shouldChooseTheShapeOfTheNextRaces(int shape) {
            isASkill(shape);

            orders("skill" + shape);
            signUp(racer);
            startTheRaceTo(0);

            verify(gameMaster)
                    .tell(ServerTextShown.builder(ScriptText.RACE_SKILL_CHOSEN)
                            .skill(shape, 1)
                            .build());
            assertThat(play.pagesOf(gameMaster)).containsExactly("admin_menu.htm");
            verify(casting).strike(racer, racer, new SkillHolder(shape, 1), LONGEST_RACE);
            wearsTheShape(racer, shape);
            play.click(racer, npc(FINISH), "finish");
            assertThat(play.pagesOf(racer)).endsWith("900104-winner.htm");
        }

        @ParameterizedTest
        @ValueSource(strings = {"skill77", "skill", "skillful"})
        void skill_shouldKeepTheShape_whenThereIsNone(String order) {
            isASkill(6_202);

            orders(order);
            signUp(racer);
            startTheRaceTo(0);

            verify(gameMaster).tell(ScriptText.RACE_SKILL_ERROR);
            verify(casting).strike(racer, racer, new SkillHolder(FROG, 1), LONGEST_RACE);
        }

        @Test
        void skill_shouldNotChange_duringARace() {
            signUp(racer);
            startTheRaceTo(0);

            orders("skill6202");
            play.click(racer, npc(START), "transform");

            verify(gameMaster).tell(ScriptText.RACE_ALREADY_STARTED);
            verify(casting, times(2)).strike(racer, racer, new SkillHolder(FROG, 1), LONGEST_RACE);
        }

        @Test
        void tele_shouldLeadToTheStart_orToTheLastFinish() {
            final Location start = new Location(18_429, 145_861, -3_090, 0, 7);
            final Location finish = new Location(CATACOMB.getX(), CATACOMB.getY(), CATACOMB.getZ(), 0, 7);
            orders("tele1");
            verify(movements).teleport(gameMaster, start);
            signUp(racer);
            startTheRaceTo(0);
            cancel();

            orders("tele1");
            verify(movements).teleport(gameMaster, finish);
            orders("tele0");
            verify(movements, times(2)).teleport(gameMaster, start);
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = "menu")
        void otherWords_shouldOnlyOpenTheMenu(String order) {
            orders(order);

            assertThat(play.pagesOf(gameMaster)).containsExactly("admin_menu.htm");
        }
    }
}
