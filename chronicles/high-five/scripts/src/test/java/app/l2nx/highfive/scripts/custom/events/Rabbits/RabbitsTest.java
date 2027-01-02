/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.Rabbits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
class RabbitsTest {
    private static final String NAME = "Rabbits";
    private static final int SNOWDEN = 900_101;
    private static final int CHEST = 900_102;
    private static final int MAGIC_EYE = 629;
    private static final int TORNADO = 630;
    private static final int RABBIT = 105;
    private static final Duration TEN_MINUTES = Duration.ofMinutes(10);
    private static final SkillHolder TO_A_RABBIT = new SkillHolder(2428, 1);
    private static final SkillHolder RAID_CURSE = new SkillHolder(4515, 1);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Casting casting = mock(Casting.class);
    private final Drops drops = mock(Drops.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final EventStarts starts = new EventStarts();

    /** Who stands there, in the order they came. */
    private final Map<Attackable, Location> come = new LinkedHashMap<>();

    private final Map<Integer, WorldObject> world = new HashMap<>();
    private int roll;
    private boolean least;
    /** What is drawn before anything else. */
    private final Deque<Integer> draws = new ArrayDeque<>();

    private FixedClockBinding clock;
    private MockedStatic<World> objects;
    private ScriptPlay play;
    private Player player;

    private final class Dice implements RandomGenerator {
        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int nextInt(int bound) {
            return roll;
        }

        /** The most of it, unless the test asks for the least. */
        @Override
        public int nextInt(int origin, int bound) {
            if (!draws.isEmpty()) {
                return draws.poll();
            }
            return least ? origin : bound - 1;
        }
    }

    @BeforeEach
    void begin() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), Dice::new);
        objects = mockStatic(World.class);
        objects.when(() -> World.findObject(anyInt())).thenAnswer(call -> world.get(call.<Integer>getArgument(0)));
        objects.when(() -> World.getPlayer(anyInt()))
                .thenAnswer(call -> world.get(call.<Integer>getArgument(0)) instanceof Player found ? found : null);
        play = new ScriptPlay(
                new Rabbits(casting, drops, starts, movements, ai, scenes, spawns, speech, ScriptPlay.timers()));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            final int handle = 1_000 + come.size();
            when(npc.getObjectId()).thenReturn(handle);
            come.put(npc, call.getArgument(1));
            world.put(handle, npc);
            return npc;
        });
        doAnswer(call -> world.remove(call.<Npc>getArgument(0).getObjectId()))
                .when(spawns)
                .despawn(any());
        player = player(1);
        play.start();
        start();
    }

    @AfterEach
    void tearDown() {
        play.close();
        objects.close();
        clock.close();
    }

    private void start() {
        WorldLoopExtension.runInPass(() -> assertThat(starts.begin(NAME)).isNull());
    }

    private boolean cancel() {
        return WorldLoopExtension.callInPass(() -> starts.cancel(NAME));
    }

    private Player player(int handle) {
        final Player one = play.player();
        when(one.getObjectId()).thenReturn(handle);
        world.put(handle, one);
        return one;
    }

    private Attackable snowden() {
        return come.keySet().iterator().next();
    }

    private Attackable chest() {
        return chests().getFirst();
    }

    private List<Attackable> chests() {
        return come.keySet().stream().filter(npc -> npc.getId() == CHEST).toList();
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getAffectRange()).thenReturn(300);
        return skill;
    }

    private void shape(Player one, int id, boolean stance) {
        final Transform transform = mock(Transform.class);
        when(transform.getId()).thenReturn(id);
        when(transform.isStance()).thenReturn(stance);
        WorldLoopExtension.runInPass(() -> Shapes.set(one, transform));
    }

    private List<ServerLineShown> lines() {
        final ArgumentCaptor<ServerLineShown> lines = ArgumentCaptor.forClass(ServerLineShown.class);
        verify(speech, atLeast(0)).announce(lines.capture());
        return lines.getAllValues();
    }

    private static ServerLineShown line(ScriptText text) {
        return ServerLineShown.announcing(text).text(ScriptText.NAME_OF_RABBITS).build();
    }

    @Test
    void begin_shouldBringSnowden_andHide76Chests() {
        assertThat(snowden().getId()).isEqualTo(SNOWDEN);
        assertThat(come.get(snowden())).isEqualTo(new Location(-59_227, -56_939, -2_039, 64_106));
        assertThat(chests()).hasSize(76).allSatisfy(chest -> {
            assertThat(come.get(chest)).isEqualTo(new Location(-58_772, -55_830, -2_030));
            verify(movements).immobilize(chest);
            verify(ai).pause(chest);
            verify(scenes).hide(chest);
        });
        assertThat(lines())
                .containsExactly(ServerLineShown.announcing(ScriptText.RABBITS_CHESTS)
                        .number(10)
                        .build());
    }

    @ParameterizedTest(name = "the least of each draw: {0}")
    @CsvSource({"true, -60653, -58146", "false, -58772, -55830"})
    void chests_shouldLieAnywhereInTheWholePlace(boolean leastOfEach, int x, int y) {
        cancel();
        come.clear();
        least = leastOfEach;

        start();

        assertThat(chests())
                .hasSize(76)
                .allSatisfy(chest -> assertThat(come.get(chest)).isEqualTo(new Location(x, y, -2_030)));
    }

    /** Nobody gets into the house beside Snowden. */
    @ParameterizedTest(name = "{0}, {1} is in the house: {2}")
    @CsvSource({
        "-59920, -57072, true",
        "-59536, -56720, true",
        "-59700, -56900, true",
        "-59921, -56900, false",
        "-59535, -56900, false",
        "-59700, -57073, false",
        "-59700, -56719, false"
    })
    void chest_shouldLieOutsideTheHouse(int x, int y, boolean inTheHouse) {
        cancel();
        come.clear();
        draws.addAll(List.of(x, y));

        start();

        assertThat(come.get(chest()))
                .isEqualTo(inTheHouse ? new Location(-58_772, -55_830, -2_030) : new Location(x, y, -2_030));
    }

    @Nested
    class AtSnowden {
        @Test
        void click_shouldOpenItsPages() {
            play.firstTalk(player, snowden());
            play.click(player, snowden(), "900101-1.htm");
            play.firstTalk(player, chest());

            assertThat(play.pagesOf(player)).containsExactly("900101.htm", "900101-1.htm", "900102.htm");
        }

        @Test
        void transform_shouldTurnThePlayer() {
            play.click(player, snowden(), "transform");

            verify(casting).strike(snowden(), player, TO_A_RABBIT);
            verify(casting, never()).endTransformation(any());
        }

        @ParameterizedTest(name = "a stance: {0}")
        @ValueSource(booleans = {false, true})
        void transform_shouldEndWhatThePlayerIsInAlready(boolean stance) {
            shape(player, RABBIT, stance);

            play.click(player, snowden(), "transform");

            final InOrder order = inOrder(casting);
            order.verify(casting).endTransformation(player);
            order.verify(casting).strike(snowden(), player, TO_A_RABBIT);
        }
    }

    @Nested
    class AChest {
        private void isHidden(boolean hidden) {
            when(chest().isInvisible()).thenReturn(hidden);
        }

        @ParameterizedTest(name = "within the range: {0}")
        @ValueSource(booleans = {true, false})
        void magicEye_shouldShowIt_fromNearby(boolean near) {
            isHidden(true);
            when(chest().isInsideRadius2D(player, 300)).thenReturn(near);

            play.castBeside(player, chest(), snowden(), skill(MAGIC_EYE));

            verify(scenes, near ? atLeast(1) : never()).show(chest());
        }

        @ParameterizedTest(name = "a draw of {0} brings {2} of {1}")
        @CsvSource({
            "99, 1540, 15",
            "81, 1540, 15",
            "80, 1538, 10",
            "61, 1538, 10",
            "60, 3936, 10",
            "41, 3936, 10",
            "40, 6387, 10",
            "26, 6387, 10",
            "25, 22025, 10",
            "16, 22025, 10",
            "15, 6622, 1",
            "11, 6622, 1",
            "10, 20034, 1",
            "6, 20034, 1",
            "5, 20004, 1",
            "1, 20004, 1"
        })
        void tornado_shouldOpenIt(int drawn, int item, int most) {
            final Attackable chest = chest();
            roll = drawn;

            play.cast(player, chest, skill(TORNADO));

            verify(drops).drop(chest, player, item, most);
            assertThat(world).doesNotContainValue(chest);
        }

        @Test
        void chest_shouldOpenOnce() {
            final Attackable chest = chest();
            final Player second = player(2);
            roll = 99;

            play.cast(player, chest, skill(TORNADO));
            when(chest.isDecayed()).thenReturn(true);
            play.cast(second, chest, skill(TORNADO));

            verify(drops).drop(chest, player, 1540, 15);
            verifyNoMoreInteractions(drops);
        }

        @Test
        void tornado_shouldLeaveNothing_forTheLowestDraw() {
            final Attackable chest = chest();

            play.cast(player, chest, skill(TORNADO));

            verifyNoInteractions(drops);
            assertThat(world).doesNotContainValue(chest);
        }

        @Test
        void tornado_shouldNotOpenIt_whileItIsHiddenOrNotTheTarget() {
            play.castBeside(player, chest(), snowden(), skill(TORNADO));
            isHidden(true);
            play.cast(player, chest(), skill(TORNADO));

            verifyNoInteractions(drops);
            verify(spawns, never()).despawn(any());
        }

        @Test
        void blow_shouldBringTheCurse_unlessItIsTheTornado() {
            play.attack(player, chest(), 1, skill(TORNADO));
            verify(casting, never()).strike(any(), any(), any());

            play.attack(player, chest(), 1, null);
            play.attack(player, chest(), 1, skill(3));

            verify(casting, atLeast(2)).strike(chest(), player, RAID_CURSE);
        }
    }

    @Nested
    class TheEnd {
        /** Whoever has begun it, and wherever they are by then. */
        @Test
        void end_shouldComeAfterTenMinutes() {
            play.pass(TEN_MINUTES.minusMillis(1));
            assertThat(world).hasSize(78);
            play.pass(Duration.ofMillis(1));

            assertThat(world.values()).containsExactly(player);
            assertThat(lines()).endsWith(line(ScriptText.EVENT_TIME_UP), line(ScriptText.EVENT_OVER));
            assertThat(cancel()).isFalse();
        }

        /** Opened or struck down, a chest is gone. */
        @Test
        void end_shouldComeWithTheLastChest() {
            final List<Attackable> chests = chests();
            final Attackable last = chests.getLast();
            final Attackable struckDown = chests.getFirst();
            chests.stream()
                    .filter(chest -> (chest != last) && (chest != struckDown))
                    .forEach(chest -> play.cast(player, chest, skill(TORNADO)));
            play.kill(player, struckDown);
            assertThat(lines()).hasSize(1);

            play.cast(player, last, skill(TORNADO));

            assertThat(lines())
                    .hasSize(3)
                    .endsWith(ServerLineShown.announcement(ScriptText.RABBITS_NO_CHESTS), line(ScriptText.EVENT_OVER));
            assertThat(world).doesNotContainValue(snowden());
            assertThat(cancel()).isFalse();
        }

        @Test
        void cancel_shouldEndIt_andItsTime() {
            final Attackable chest = chest();
            assertThat(cancel()).isTrue();
            play.pass(TEN_MINUTES);

            assertThat(world.values()).containsExactly(player);
            assertThat(lines()).hasSize(2).endsWith(line(ScriptText.EVENT_OVER));
            play.attack(player, chest, 1, null);
            verify(casting, never()).strike(any(), any(), any());
        }

        @Test
        void end_shouldTurnBack_onlyWhoIsStillARabbit() {
            final Player somethingElse = player(2);
            final Player gone = player(3);
            final Player neverTurned = player(4);
            for (Player one : List.of(player, somethingElse, gone)) {
                play.click(one, snowden(), "transform");
            }
            shape(player, RABBIT, false);
            shape(somethingElse, 6, false);
            shape(gone, RABBIT, false);
            shape(neverTurned, RABBIT, false);
            world.remove(3);

            cancel();

            verify(casting).endTransformation(player);
            verify(casting, atLeast(1)).endTransformation(any());
            for (Player one : List.of(somethingElse, gone, neverTurned)) {
                verify(casting, never()).endTransformation(one);
            }
        }

        @Test
        void begin_shouldBeginFresh_afterTheLastOne() {
            play.click(player, snowden(), "transform");
            shape(player, RABBIT, false);
            cancel();
            come.clear();

            start();
            assertThat(chests()).hasSize(76);
            cancel();

            verify(casting).endTransformation(player);
            assertThat(world.values()).containsExactly(player);
        }
    }
}
