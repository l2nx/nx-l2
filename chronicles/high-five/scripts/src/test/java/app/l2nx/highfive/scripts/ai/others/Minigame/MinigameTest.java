/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.Minigame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MinigameTest {
    private static final int SUMIEL = 32_758;
    private static final int FURNACE = 18_913;
    private static final int CHEST = 18_911;
    private static final int TORCH_LIGHT = 9_059;
    private static final int FURNACES = 9;
    private static final int UNLIT_TORCHLIGHT = 15_540;
    private static final int TORCHLIGHT = 15_485;
    private static final NpcStringId BEGINS = NpcStringId.THE_FURNACE_WILL_GO_OUT_WATCH_AND_SEE;
    private static final NpcStringId YOUR_TURN = NpcStringId.NOW_LIGHT_THE_FURNACE_S_FIRE;
    private static final NpcStringId ONCE_MORE = NpcStringId.AH_IS_THIS_FAILURE_BUT_IT_LOOKS_LIKE_I_CAN_KEEP_GOING;
    private static final NpcStringId FAILED = NpcStringId.AH_I_VE_FAILED_GOING_FURTHER_WILL_BE_DIFFICULT;
    private static final NpcStringId WON = NpcStringId.OH_YOU_VE_SUCCEEDED;
    private static final NpcStringId TIME_IS_UP = NpcStringId.TIME_IS_UP_AND_YOU_HAVE_FAILED_ANY_MORE_WILL_BE_DIFFICULT;

    private final Bag bag = new Bag().with(UNLIT_TORCHLIGHT, 5);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final Map<Integer, Npc> world = new HashMap<>();
    /** The furnaces that burn now, by their place in the room. */
    private final List<Integer> burning = new ArrayList<>();

    private final Location place = new Location(110_500, -82_200, -1_584);
    /** Nine numbers for each game; they begin anew with the next one. */
    private List<Integer> draws = IntStream.range(0, FURNACES).boxed().toList();

    private Iterator<Integer> dice = draws.iterator();
    private FixedClockBinding clock;
    private MockedStatic<World> objects;
    private ScriptPlay play;
    private Player player;
    private Npc sumiel;
    private List<Npc> furnaces;

    @BeforeEach
    void aRoom() {
        final RandomGenerator random = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                assertThat(bound).isEqualTo(FURNACES);
                if (!dice.hasNext()) {
                    dice = draws.iterator();
                }
                return dice.next();
            }
        };
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> random);
        objects = mockStatic(World.class, CALLS_REAL_METHODS);
        objects.when(() -> World.findObject(anyInt())).thenAnswer(call -> world.get(call.<Integer>getArgument(0)));
        play = new ScriptPlay(
                new Minigame(bag, movements, ai, neighbours, scenes, spawns, speech, ScriptPlay.timers()));
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    when(npc.getTarget()).thenReturn(call.getArgument(1));
                    return null;
                })
                .when(ai)
                .aimAt(any(), any());
        player = play.player();
        when(player.getLocation()).thenReturn(place);
        sumiel = play.npc(SUMIEL);
        furnaces = roomOf(sumiel, 0);
        doAnswer(call -> {
                    final Integer furnace = furnaces.indexOf(call.<Npc>getArgument(0));
                    burning.remove(furnace);
                    if (call.<Integer>getArgument(1) == 1) {
                        burning.add(furnace);
                    }
                    return null;
                })
                .when(scenes)
                .changeLook(any(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
        objects.close();
        clock.close();
    }

    private List<Npc> roomOf(Npc owner, int firstHandle) {
        final List<Npc> room = new ArrayList<>();
        for (int i = 0; i < FURNACES; i++) {
            final Npc furnace = play.npc(FURNACE);
            when(furnace.getObjectId()).thenReturn(firstHandle + i);
            when(neighbours.of(furnace, 1_000, SUMIEL)).thenReturn(List.of(owner));
            world.put(firstHandle + i, furnace);
            room.add(furnace);
        }
        when(neighbours.of(owner, 1_000, FURNACE)).thenReturn(room);
        return room;
    }

    @Nested
    class TheBegin {
        @Test
        void restart_shouldNeedAnUnlitTorchlight() {
            bag.takeAll(player, UNLIT_TORCHLIGHT);

            restart(player);

            assertThat(play.pagesOf(player)).containsExactly("32758-05.html");
            assertThat(bag.content()).isEmpty();
            verifyNoInteractions(speech, ai);
        }

        @Test
        void restart_shouldTurnTheTorchlight_andTakeThePlayerAsTheOne() {
            restart(player);

            assertThat(play.pagesOf(player)).isEmpty();
            assertThat(bag.content()).isEqualTo(Map.of(UNLIT_TORCHLIGHT, 4L, TORCHLIGHT, 1L));
            verify(speech).say(sumiel, BEGINS);
            verify(ai).aimAt(sumiel, player);
        }

        @Test
        void restart_shouldTakeNothing_whileAnotherPlays() {
            restart(play.player());
            final Map<Integer, Long> before = bag.content();

            restart(player);

            assertThat(play.pagesOf(player)).containsExactly("32758-04.html");
            assertThat(bag.content()).isEqualTo(before);
        }

        @Test
        void restart_shouldShowTheWholeOrderAnew_andEndTheTimesOfTheGameBefore() {
            restart(player);
            passSeconds(8);

            restart(player);

            verify(speech, never()).say(sumiel, YOUR_TURN);
            // At 32 seconds of the game before nothing happens.
            passSeconds(24);
            verify(speech, never()).say(sumiel, YOUR_TURN);
            passSeconds(8);
            verify(speech).say(sumiel, YOUR_TURN);
            passSeconds(157);
            verify(speech, never()).say(sumiel, TIME_IS_UP);
            passSeconds(1);
            verify(speech).say(sumiel, TIME_IS_UP);
        }

        @Test
        void restart_shouldGiveAllAttemptsAnew_andStopListening() {
            listenTo(player);
            torch(player, furnaces.getLast());
            torch(player, furnaces.getLast());

            restart(player);
            torch(player, furnaces.getLast());
            play.firstTalk(player, sumiel);
            assertThat(play.pagesOf(player)).containsExactly("32758-07.html");

            clearInvocations(speech);
            passSeconds(32);
            torch(player, furnaces.getLast());
            verify(speech).say(sumiel, ONCE_MORE);
        }

        @Test
        void restart_shouldBeFree_whenThePlayerBeforeIsGone() {
            listenTo(play.player());
            when(sumiel.getTarget()).thenReturn(null);
            play.firstTalk(player, sumiel);

            listenTo(player);
            furnaces.forEach(furnace -> torch(player, furnace));

            assertThat(play.pagesOf(player)).containsExactly("32758-08.html");
            verify(speech).say(sumiel, WON);
        }
    }

    @Nested
    class TheOrder {
        @Test
        void furnaces_shouldLightUpOneAfterTheOther() {
            draws = List.of(8, 0, 0, 3, 4, 5, 6, 7, 1);
            dice = draws.iterator();
            restart(player);

            play.pass(Duration.ofMillis(999));
            assertThat(burning).isEmpty();
            play.pass(Duration.ofMillis(1));
            assertThat(burning).hasSize(FURNACES);
            passSeconds(2);
            assertThat(burning).isEmpty();

            play.pass(Duration.ofMillis(1_999));
            for (int furnace : draws) {
                assertThat(burning).isEmpty();
                play.pass(Duration.ofMillis(1));
                assertThat(burning).containsExactly(furnace);
                passSeconds(2);
                assertThat(burning).isEmpty();
                play.pass(Duration.ofMillis(999));
            }

            verify(speech, never()).say(sumiel, YOUR_TURN);
            play.pass(Duration.ofMillis(1));
            verify(speech).say(sumiel, YOUR_TURN);
            assertThat(burning).hasSize(FURNACES);
            passSeconds(2);
            assertThat(burning).isEmpty();
        }

        @Test
        void torch_shouldDoNothing_whileTheOrderIsShown() {
            restart(player);
            passSeconds(31);

            torch(player, furnaces.getFirst());
            torch(player, furnaces.getLast());

            verify(speech).say(any(), any());
        }

        @Test
        void time_shouldBeUp_after190Seconds() {
            restart(player);
            passSeconds(119);
            verify(speech, never()).say(sumiel, NpcStringId.THERE_S_ABOUT_1_MINUTE_LEFT);
            passSeconds(1);
            verify(speech).say(sumiel, NpcStringId.THERE_S_ABOUT_1_MINUTE_LEFT);
            passSeconds(59);
            verify(speech, never()).say(sumiel, NpcStringId.THERE_S_JUST_10_SECONDS_LEFT);
            passSeconds(1);
            verify(speech).say(sumiel, NpcStringId.THERE_S_JUST_10_SECONDS_LEFT);
            passSeconds(9);
            torch(player, furnaces.getFirst());
            verify(speech, never()).say(sumiel, TIME_IS_UP);

            passSeconds(1);

            verify(speech).say(sumiel, TIME_IS_UP);
            assertThat(burning).containsExactly(0);
            passSeconds(1);
            assertThat(burning).isEmpty();
            torch(player, furnaces.getLast());
            verify(speech, never()).say(sumiel, ONCE_MORE);
            play.firstTalk(player, sumiel);
            assertThat(play.pagesOf(player)).containsExactly("32758.html");
        }
    }

    @Nested
    class TheTorch {
        @Test
        void torch_shouldLightTheFurnace_whenItIsTheNextOfTheOrder() {
            listenTo(player);

            torch(player, furnaces.getFirst());

            assertThat(burning).containsExactly(0);
            passSeconds(2);
            assertThat(burning).isEmpty();
            verify(speech, never()).say(sumiel, ONCE_MORE);
        }

        @Test
        void wholeOrder_shouldBringAChest_alsoWhenAFurnaceComesTwice() {
            draws = List.of(4, 4, 1, 2, 3, 0, 5, 6, 8);
            dice = draws.iterator();
            listenTo(player);

            draws.stream().limit(8).forEach(furnace -> torch(player, furnaces.get(furnace)));
            verifyNoInteractions(spawns);
            torch(player, furnaces.get(8));

            verify(spawns).spawnNear(CHEST, place);
            verify(speech).say(sumiel, WON);
            assertThat(burning).hasSize(FURNACES);
            torch(player, furnaces.get(0));
            verify(speech, never()).say(sumiel, ONCE_MORE);

            passSeconds(3);
            play.firstTalk(player, sumiel);
            passSeconds(1);
            play.firstTalk(player, sumiel);
            assertThat(play.pagesOf(player)).containsExactly("32758-07.html", "32758.html");
            passSeconds(200);
            verify(speech, never()).say(sumiel, TIME_IS_UP);
        }

        @Test
        void wrongTorch_shouldBeginTheNextAttemptWithTheFirstOfTheOrder() {
            listenTo(player);
            torch(player, furnaces.getFirst());
            torch(player, furnaces.getLast());
            assertThat(burning).hasSize(FURNACES);

            furnaces.forEach(furnace -> torch(player, furnace));

            verify(speech).say(sumiel, ONCE_MORE);
            verify(speech).say(sumiel, WON);
        }

        @Test
        void thirdWrongTorch_shouldEndTheGame() {
            listenTo(player);
            torch(player, furnaces.getLast());
            torch(player, furnaces.getLast());

            torch(player, furnaces.getLast());

            verify(speech, times(2)).say(sumiel, ONCE_MORE);
            verify(speech).say(sumiel, FAILED);
            furnaces.forEach(furnace -> torch(player, furnace));
            verifyNoInteractions(spawns);
            passSeconds(4);
            play.firstTalk(player, sumiel);
            assertThat(play.pagesOf(player)).containsExactly("32758.html");
        }

        @ParameterizedTest(name = "{0} failed: {1}")
        @CsvSource({"0, 32758-07.html", "1, 32758-02.html", "2, 32758-03.html"})
        void firstTalk_shouldTellWhichAttemptItIs(int failures, String page) {
            listenTo(player);
            for (int i = 0; i < failures; i++) {
                torch(player, furnaces.getLast());
            }

            play.firstTalk(player, sumiel);

            assertThat(play.pagesOf(player)).containsExactly(page);
        }

        @Test
        void torch_shouldCountOnlyFromThePlayerOfTheGame_atTheirRoom_andNoOtherSkill() {
            final Npc otherSumiel = play.npc(SUMIEL);
            final List<Npc> otherFurnaces = roomOf(otherSumiel, 100);
            listenTo(player);
            clearInvocations(speech);

            torch(play.player(), furnaces.getLast());
            torch(player, otherFurnaces.getLast());
            furnaces.forEach(witness -> play.castBeside(player, witness, furnaces.getLast(), skill(1)));
            verifyNoInteractions(speech);

            final Player stranger = play.player();
            play.firstTalk(stranger, sumiel);
            play.firstTalk(stranger, otherSumiel);
            assertThat(play.pagesOf(stranger)).containsExactly("32758-04.html", "32758.html");
        }
    }

    @Test
    void furnace_shouldStandAsADummy() {
        play.spawn(furnaces.getFirst());

        verify(ai).takeSide(furnaces.getFirst(), Disposition.DUMMY);
    }

    @Test
    void chest_shouldDoNothing_andVanishAfterThreeMinutes() {
        final Npc chest = play.npc(CHEST);

        play.spawn(chest);

        verify(ai).pause(chest);
        passSeconds(179);
        verify(spawns, never()).despawn(any());
        passSeconds(1);
        verify(spawns).despawn(chest);
    }

    @Test
    void links_shouldLeadOut() {
        play.click(player, sumiel, "32758-06.html");
        play.click(player, sumiel, "teleport1");
        play.click(player, sumiel, "teleport2");

        assertThat(play.pagesOf(player)).containsExactly("32758-06.html");
        verify(movements).teleport(player, new Location(113_187, -85_388, -3_424));
        verify(movements).teleport(player, new Location(118_833, -80_589, -2_688));
    }

    /** One by one: a timer that sets the next one counts from the pass it runs in. */
    private void passSeconds(int seconds) {
        for (int i = 0; i < seconds; i++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    private void restart(Player who) {
        play.click(who, sumiel, "restart");
    }

    /** From the click to the moment Sumiel lets the player light the furnaces, and until they are out again. */
    private void listenTo(Player who) {
        restart(who);
        passSeconds(34);
    }

    /** Every furnace of both rooms hears of it, as on the server. */
    private void torch(Player who, Npc target) {
        final Skill light = skill(TORCH_LIGHT);
        List.copyOf(world.values()).forEach(witness -> play.castBeside(who, witness, target, light));
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }
}
