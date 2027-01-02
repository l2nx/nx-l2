/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQSanctumOfTheLordsOfDawn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests.Q00195_SevenSignsSecretRitualOfThePriests;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQSanctumOfTheLordsOfDawnTest {
    private static final int TEMPLATE = 111;
    private static final int LIGHT_OF_DAWN = 32_575;
    private static final int PASSWORD_DEVICE = 32_577;
    private static final int IDENTITY_DEVICE = 32_578;
    private static final int DARKNESS_OF_DAWN = 32_579;
    private static final int BOOKSHELF = 32_580;
    private static final int PRIEST = 18_828;
    private static final int CARD = 13_822;
    private static final int SHAPE_OF_A_GUARD = 113;
    private static final Location ENTRANCE = new Location(-76_161, 213_401, -7_120);
    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration LOOK = Duration.ofSeconds(2);
    private static final Duration UNTIL_THE_PRIESTS_COME = Duration.ofSeconds(35);

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Quests quests = mock(Quests.class);
    private final QuestProgress quest = mock(QuestProgress.class);
    private final Items items = mock(Items.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Speech speech = mock(Speech.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene film = mock(Scene.class);
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Doors> doors;
    private MockedStatic<Shapes> shapes;
    private MockedStatic<Replication> sights;
    private DungeonStage stage;
    private ScriptPlay play;
    private Spawns spawns;
    private Player player;

    @BeforeEach
    void setUp() {
        doors = bind(Doors.class);
        shapes = bind(Shapes.class);
        sights = bind(Replication.class);
        when(quests.of(any(), eq(Q00195_SevenSignsSecretRitualOfThePriests.class)))
                .thenReturn(quest);
        when(scenes.forPlayers(any())).thenReturn(film);
        stage = new DungeonStage();
        bindings.add(stage);
        spawns = stage.spawns();
        stage.group("general", DARKNESS_OF_DAWN, IDENTITY_DEVICE, IDENTITY_DEVICE, PASSWORD_DEVICE, BOOKSHELF);
        stage.group("save_point1", 18_834);
        stage.group("save_point2", 18_835);
        stage.group("save_point3", 27_351);
        stage.group("save_point4", 18_834);
        stage.group("high_priest_of_dawn", PRIEST);
        play = stage.play(new SSQSanctumOfTheLordsOfDawn(
                new Reflections(), quests, items, ScriptPlay.timers(), spawns, movements, ai, speech, scenes));
        player = stage.player("Leona");
        disguise(true, true);
        when(quest.isAtStep(3)).thenReturn(true);
    }

    private <T> MockedStatic<T> bind(Class<T> type) {
        final MockedStatic<T> bound = mockStatic(type);
        bindings.add(bound);
        return bound;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private void disguise(boolean hasTheCard, boolean hasTheShape) {
        when(items.has(player, CARD)).thenReturn(hasTheCard);
        shapes.when(() -> Shapes.idOf(player)).thenReturn(hasTheShape ? SHAPE_OF_A_GUARD : 0);
    }

    private void enter() {
        play.talk(player, LIGHT_OF_DAWN);
    }

    @Nested
    class Entry {
        @Test
        void player_shouldEnterAlone_andCallTheGuardsOneByOne() {
            final Player friend = stage.player("Marcus");
            stage.party(player, friend);

            enter();

            assertThat(stage.templatesOfTheRuns()).containsExactly(TEMPLATE);
            verify(player).teleToLocation(ENTRANCE, stage.dungeon().getId(), 0);
            assertThat(friend.getInstanceId()).isZero();
            assertThat(play.pagesOf(player)).containsExactly("32575-01.html");
            assertThat(stage.calledGroups())
                    .containsExactly("save_point1", "save_point2", "save_point3", "save_point4");
            verify(stage.dungeon(), times(4)).spawnGroupInTurn(any(), any(), any());
        }

        @Test
        void return_shouldCallNobody() {
            enter();
            stage.put(player, 0);

            enter();

            assertThat(player.getInstanceId()).isEqualTo(stage.dungeon().getId());
            assertThat(stage.calledGroups()).hasSize(4);
        }

        @ParameterizedTest(name = "at the third step {0}, with the card {1}, in the shape {2}")
        @CsvSource({"false, true, true", "true, false, true", "true, true, false"})
        void player_shouldStayOutside(boolean atTheStep, boolean hasTheCard, boolean hasTheShape) {
            when(quest.isAtStep(3)).thenReturn(atTheStep);
            disguise(hasTheCard, hasTheShape);

            enter();

            assertThat(play.pagesOf(player)).containsExactly("32575-02.html");
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }
    }

    @Nested
    class Guards {
        private Attackable guard(int number) {
            return stage.npcs(18_834, 18_835, 27_351)
                    .skip(number - 1L)
                    .findFirst()
                    .orElseThrow();
        }

        @ParameterizedTest(name = "guard of group {0}")
        @CsvSource({
            "1, -75775, 213415, -7120, INTRUDER_PROTECT_THE_PRIESTS_OF_DAWN",
            "2, -74959, 209240, -7472, HOW_DARE_YOU_INTRUDE_WITH_THAT_TRANSFORMATION_GET_LOST",
            "3, -77699, 208905, -7640, WHO_ARE_YOU_A_NEW_FACE_LIKE_YOU_CAN_T_APPROACH_THIS_PLACE",
            "4, -79939, 205857, -7888, INTRUDER_PROTECT_THE_PRIESTS_OF_DAWN"
        })
        void guard_shouldSendTheIntruderToItsCorner_2SecondsAfterItHasNoticedThem(
                int number, int x, int y, int z, NpcStringId line) {
            enter();
            final Attackable guard = guard(number);

            play.approach(player, guard, false);

            verify(ai).pause(guard);
            sights.verify(() -> Replication.emit(guard, SkillAnimationPlayed.of(guard, player, 5_978, 1, 2_000)));
            play.pass(LOOK.minus(A_MOMENT));
            verifyNoInteractions(movements, speech);
            play.pass(A_MOMENT);
            verify(speech).say(guard, line);
            verify(movements).teleport(player, new Location(x, y, z));
        }

        @ParameterizedTest(name = "out of the game: {0}")
        @ValueSource(booleans = {true, false})
        void guard_shouldGoItsRoundsAgain_alsoWhenTheIntruderHasLeftMeanwhile(boolean outOfTheGame) {
            enter();
            final Attackable guard = guard(1);
            play.approach(player, guard, false);

            if (outOfTheGame) {
                when(player.isOnline()).thenReturn(false);
                WorldLoopExtension.runInPass(() -> Lives.end(player));
            } else {
                stage.put(player, 0);
            }
            play.pass(LOOK);

            verifyNoInteractions(movements);
            final InOrder then = inOrder(ai);
            then.verify(ai).forgive(guard, player);
            then.verify(ai).resume(guard);
        }

        @Test
        void guard_shouldSendTheIntruderBackOnce_whenItNoticesThemTwice() {
            enter();
            final Attackable guard = guard(1);

            play.approach(player, guard, false);
            play.pass(A_MOMENT);
            play.approach(player, guard, false);
            play.pass(LOOK);
            play.pass(LOOK);
            verify(movements).teleport(eq(player), any());

            play.approach(player, guard, false);
            play.pass(LOOK);
            verify(movements, times(2)).teleport(eq(player), any());
        }

        /** The server brings back the same object, in a new life. */
        @Test
        void guard_shouldKnowItsCorner_whenItHasComeBack() {
            enter();
            final Attackable guard = guard(2);
            WorldLoopExtension.runInPass(() -> Lives.end(guard));

            play.approach(player, guard, false);
            play.pass(LOOK);

            verify(movements).teleport(player, new Location(-74_959, 209_240, -7_472));
        }
    }

    @Nested
    class Devices {
        private static final int STORAGE = 17_240_001;
        private static final int RITUAL = 17_240_003;
        private static final int TO_THE_BOOKSHELF = 17_240_005;

        private Door door(int id) {
            final Door door = mock(Door.class);
            when(stage.dungeon().getDoor(id)).thenReturn(door);
            return door;
        }

        private Attackable device(int number) {
            return stage.npcs(IDENTITY_DEVICE).skip(number - 1L).findFirst().orElseThrow();
        }

        /** Each device serves once. */
        private void hasGoneForGood(Attackable device) {
            final InOrder order = inOrder(spawns);
            order.verify(spawns).neverBringBack(device);
            order.verify(spawns).despawn(device);
        }

        private void openTheStorage() {
            door(STORAGE);
            door(RITUAL);
            play.talk(player, device(1));
        }

        @Test
        void firstDevice_shouldOpenTheStorage_forTheCard() {
            enter();
            final Door storage = door(STORAGE);

            play.talk(player, device(1));

            doors.verify(() -> Doors.open(storage));
            final InOrder read = inOrder(player);
            read.verify(player).tell(MessageKey.BY_USING_THE_INVISIBLE_SKILL_SNEAK_INTO_THE_DAWN_S_DOCUMENT_STORAGE);
            read.verify(player).tell(MessageKey.MALE_GUARDS_CAN_DETECT_THE_CONCEALMENT_BUT_THE_FEMALE_GUARDS_CANNOT);
            read.verify(player)
                    .tell(
                            MessageKey
                                    .FEMALE_GUARDS_NOTICE_THE_DISGUISES_FROM_FAR_AWAY_BETTER_THAN_THE_MALE_GUARDS_DO_SO_BEWARE);
            hasGoneForGood(device(1));
            assertThat(play.pagesOf(player)).last().isEqualTo("32578-01.html");
            verifyNoInteractions(film);
        }

        @Test
        void secondDevice_shouldOpenTheWayToTheRitual_andShowIt() {
            enter();
            openTheStorage();
            final Door ritual = door(RITUAL);

            play.talk(player, device(2));

            doors.verify(() -> Doors.open(ritual));
            verify(scenes).forPlayers(List.of(player));
            verify(film).movie(Movie.SSQ_RITUAL_OF_PRIEST);
            hasGoneForGood(device(2));
            assertThat(play.pagesOf(player)).last().isEqualTo("32578-01.html");
        }

        @ParameterizedTest(name = "with the card {0}, in the shape {1}")
        @CsvSource({"false, true", "true, false"})
        void device_shouldStayShut_forWhoIsNoGuard(boolean hasTheCard, boolean hasTheShape) {
            enter();
            disguise(hasTheCard, hasTheShape);

            play.talk(player, device(1));

            assertThat(play.pagesOf(player)).last().isEqualTo("32578-02.html");
            doors.verifyNoInteractions();
            verifyNoInteractions(spawns);
        }

        @ParameterizedTest(name = "outside by then: {0}")
        @CsvSource({"true", "false"})
        void priests_shouldCome35SecondsAfterTheFilmHasBegun(boolean outside) {
            enter();
            openTheStorage();
            play.talk(player, device(2));
            if (outside) {
                stage.put(player, 0);
            }

            play.pass(UNTIL_THE_PRIESTS_COME.minus(A_MOMENT));
            assertThat(stage.npcs(PRIEST)).isEmpty();
            play.pass(A_MOMENT);

            assertThat(stage.last(PRIEST).getInstanceId())
                    .isEqualTo(stage.dungeon().getId());
            verify(player).tell(MessageKey.BY_USING_THE_SKILL_OF_EINHASAD_S_HOLY_SWORD_DEFEAT_THE_EVIL_LILIMS);
        }

        /** The devices are gone by then: without the priests the run could not be finished. */
        @Test
        void priests_shouldCome_alsoWhenThePlayerHasLeftTheGameMeanwhile() {
            enter();
            openTheStorage();
            play.talk(player, device(2));
            stage.logOut(player);
            WorldLoopExtension.runInPass(() -> Lives.end(player));

            play.pass(UNTIL_THE_PRIESTS_COME);

            assertThat(stage.npcs(PRIEST)).hasSize(1);
        }

        @Test
        void priests_shouldBeNoNews_forWhoHasLeftTheRunForGood() {
            enter();
            openTheStorage();
            play.talk(player, device(2));
            play.talk(player, stage.last(DARKNESS_OF_DAWN));

            play.pass(UNTIL_THE_PRIESTS_COME);

            verify(player, never()).tell(MessageKey.BY_USING_THE_SKILL_OF_EINHASAD_S_HOLY_SWORD_DEFEAT_THE_EVIL_LILIMS);
        }

        @Test
        void priests_shouldNotCome_onceTheRunIsClosed() {
            enter();
            openTheStorage();
            play.talk(player, device(2));
            stage.close(stage.dungeon());

            play.pass(UNTIL_THE_PRIESTS_COME);

            assertThat(stage.npcs(PRIEST)).isEmpty();
        }

        @Test
        void passwordDevice_shouldOpenTheWayToTheBookshelf() {
            enter();
            final Door door = door(TO_THE_BOOKSHELF);

            play.talk(player, stage.last(PASSWORD_DEVICE));

            doors.verify(() -> Doors.open(door));
            assertThat(play.pagesOf(player)).last().isEqualTo("32577-01.html");
        }

        @Test
        void darknessOfDawn_shouldLeadOutForGood() {
            enter();
            final int run = stage.dungeon().getId();

            play.talk(player, stage.last(DARKNESS_OF_DAWN));

            verify(player).teleToLocation(new Location(-12_585, 122_305, -2_989), 0, 0);
            assertThat(play.pagesOf(player)).last().isEqualTo("32579-01.html");
            enter();
            assertThat(player.getInstanceId()).isNotEqualTo(run);
        }

        @Test
        void bookshelf_shouldEndTheRunIn5Minutes_andLeadAwayFromIt() {
            enter();

            play.talk(player, stage.last(BOOKSHELF));

            verify(stage.dungeon()).setDuration(300_000);
            verify(movements).teleport(player, new Location(-75_925, 213_399, -7_128));
            assertThat(play.pagesOf(player)).last().isEqualTo("32580-01.html");
        }
    }
}
