/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.Elpies.Elpies;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.DATAPACK")
class ElpiesTest {
    private static final String NAME = "Elpies";
    private static final int ELPY = 900_100;
    private static final Duration SECOND = Duration.ofSeconds(1);
    private static final Duration TWO_MINUTES = Duration.ofMinutes(2);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Drops drops = mock(Drops.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final EventStarts starts = new EventStarts();
    private final List<Attackable> come = new ArrayList<>();
    private final List<Location> places = new ArrayList<>();
    private final Map<Integer, Npc> world = new HashMap<>();
    private final Dice dice = new Dice();
    private FixedClockBinding clock;
    private MockedStatic<World> objects;
    private ScriptPlay play;
    private Player killer;

    /** What is not laid is the lowest. */
    private static final class Dice implements RandomGenerator {
        private final Deque<Integer> laid = new ArrayDeque<>();

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int nextInt(int bound) {
            return laid.isEmpty() ? 0 : laid.remove();
        }

        /** The most of it. */
        @Override
        public int nextInt(int origin, int bound) {
            return bound - 1;
        }
    }

    @BeforeEach
    void setUp() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        objects = mockStatic(World.class);
        objects.when(() -> World.findObject(anyInt())).thenAnswer(call -> world.get(call.<Integer>getArgument(0)));
        play = new ScriptPlay(new Elpies(drops, starts, spawns, speech, ScriptPlay.timers()));
        when(spawns.spawnNear(eq(ELPY), any())).thenAnswer(call -> {
            final Attackable elpy = play.npc(ELPY);
            final int handle = 1_000 + come.size();
            when(elpy.getObjectId()).thenReturn(handle);
            come.add(elpy);
            places.add(call.getArgument(1));
            world.put(handle, elpy);
            return elpy;
        });
        doAnswer(call -> world.remove(call.<Npc>getArgument(0).getObjectId()))
                .when(spawns)
                .despawn(any());
        killer = play.player();
        play.start();
    }

    @AfterEach
    void tearDown() {
        play.close();
        objects.close();
        clock.close();
    }

    private void begin() {
        WorldLoopExtension.runInPass(() -> assertThat(starts.begin(NAME)).isNull());
    }

    private void kill(Attackable elpy) {
        world.remove(elpy.getObjectId());
        play.kill(killer, elpy);
    }

    /** @return whether it has run until now */
    private boolean cancel() {
        return WorldLoopExtension.callInPass(() -> starts.cancel(NAME));
    }

    private List<ServerLineShown> lines() {
        final ArgumentCaptor<ServerLineShown> lines = ArgumentCaptor.forClass(ServerLineShown.class);
        verify(speech, atLeast(0)).announce(lines.capture());
        return lines.getAllValues();
    }

    private static ServerLineShown line(ScriptText text) {
        return ServerLineShown.announcing(text).text(ScriptText.NAME_OF_ELPIES).build();
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource({
        "0, Aden, 148341, 28560, -2200",
        "1, Dion, 19200, 145782, -3081",
        "2, Gludin, -81420, 151175, -3125",
        "3, Hunters Village, 117141, 77072, -2700",
        "4, Oren, 82940, 54126, -1490"
    })
    void begin_shouldBringAHundred_toOneOfFiveTowns(int drawn, String town, int x, int y, int z) {
        dice.laid.add(drawn);

        begin();

        assertThat(places).hasSize(100).allSatisfy(place -> {
            assertThat(place.getX()).isEqualTo(x);
            assertThat(place.getY()).isEqualTo(y);
            assertThat(place.getZ()).isEqualTo(z);
        });
        assertThat(lines())
                .containsExactly(ServerLineShown.announcing(ScriptText.ELPIES_INVADE)
                        .text(town)
                        .number(2)
                        .build());
    }

    @ParameterizedTest(name = "a draw of {0} brings {2} of {1}")
    @CsvSource({
        "99, 1540, 15",
        "80, 1540, 15",
        "79, 1538, 10",
        "60, 1538, 10",
        "59, 3936, 10",
        "40, 3936, 10",
        "39, 6387, 10",
        "25, 6387, 10",
        "24, 22025, 10",
        "15, 22025, 10",
        "14, 6622, 1",
        "10, 6622, 1",
        "9, 20034, 1",
        "5, 20034, 1",
        "4, 20004, 1",
        "0, 20004, 1"
    })
    void kill_shouldDropSomethingToUse(int roll, int item, int most) {
        begin();
        dice.laid.add(roll);

        kill(come.getFirst());

        verify(drops).drop(come.getFirst(), killer, item, most);
        verify(drops).drop(come.getFirst(), killer, 1462, 20);
        verify(drops, times(2)).drop(any(), any(), anyInt(), anyLong());
    }

    @ParameterizedTest(name = "a draw of {0} brings {2} of {1}")
    @CsvSource({
        "99, 1458, 100",
        "80, 1458, 100",
        "79, 1459, 80",
        "60, 1459, 80",
        "59, 1460, 60",
        "40, 1460, 60",
        "39, 1461, 30",
        "20, 1461, 30",
        "19, 1462, 20",
        "0, 1462, 20"
    })
    void kill_shouldDropCrystals_byADrawOfTheirOwn(int roll, int item, int most) {
        begin();
        dice.laid.addAll(List.of(0, roll));

        kill(come.getFirst());

        verify(drops).drop(come.getFirst(), killer, item, most);
        verify(drops).drop(come.getFirst(), killer, 20004, 1);
    }

    @Test
    void lastKill_shouldEndTheEvent() {
        begin();

        come.subList(0, 99).forEach(this::kill);
        assertThat(lines()).hasSize(1);
        kill(come.getLast());

        assertThat(lines())
                .endsWith(ServerLineShown.announcement(ScriptText.ELPIES_ALL_KILLED), line(ScriptText.EVENT_OVER));
        assertThat(cancel()).isFalse();
    }

    /** They come in turns, so the first one may be dead before the second one is there. */
    @Test
    void kill_shouldNotEndTheEvent_whileOthersHaveStillToCome() {
        // Each of them takes so long that the next one has to wait.
        final MassWork previous = MassWork.swap(new MassWork(() -> come.size() * SECOND.toNanos()));
        try {
            begin();
            assertThat(come).hasSize(1);

            kill(come.getFirst());
            play.pass(Duration.ofMillis(100));
            assertThat(come).as("the event goes on").hasSizeGreaterThan(1);

            assertThat(cancel()).isTrue();
            final int comeBeforeTheEnd = come.size();
            play.pass(SECOND);
            assertThat(come).as("nobody comes after the end").hasSize(comeBeforeTheEnd);
            assertThat(world).isEmpty();
        } finally {
            MassWork.swap(previous);
        }
    }

    @Test
    void end_shouldComeAfterTwoMinutes_andTakeWhoStillRuns() {
        begin();
        kill(come.getFirst());

        play.pass(TWO_MINUTES.minusMillis(1));
        assertThat(world).hasSize(99);
        play.pass(Duration.ofMillis(1));

        assertThat(world).isEmpty();
        assertThat(lines()).endsWith(line(ScriptText.EVENT_TIME_UP), line(ScriptText.EVENT_OVER));
        assertThat(cancel()).isFalse();
    }

    @Test
    void cancel_shouldEndIt_andItsTime() {
        begin();

        assertThat(cancel()).isTrue();
        play.pass(TWO_MINUTES);

        assertThat(world).isEmpty();
        assertThat(lines()).hasSize(2).endsWith(line(ScriptText.EVENT_OVER));
    }

    @Test
    void kill_shouldDropNothing_onceItIsOver() {
        begin();
        cancel();

        play.kill(killer, come.getFirst());

        verifyNoInteractions(drops);
    }

    @Test
    void end_shouldLeaveAlone_whoHasGotTheHandleOfAnElpy() {
        begin();
        final Npc other = mock(Npc.class);
        world.put(come.getFirst().getObjectId(), other);

        play.pass(TWO_MINUTES);

        verify(spawns, never()).despawn(other);
        verify(spawns, times(99)).despawn(any());
    }

    @Test
    void begin_shouldBringAHundredAgain_afterAnEventThatWasCancelled() {
        begin();
        kill(come.getFirst());
        cancel();
        come.clear();

        begin();
        assertThat(come).hasSize(100);
        come.subList(0, 99).forEach(this::kill);
        assertThat(lines()).doesNotContain(ServerLineShown.announcement(ScriptText.ELPIES_ALL_KILLED));
        kill(come.getLast());

        assertThat(lines()).contains(ServerLineShown.announcement(ScriptText.ELPIES_ALL_KILLED));
    }
}
