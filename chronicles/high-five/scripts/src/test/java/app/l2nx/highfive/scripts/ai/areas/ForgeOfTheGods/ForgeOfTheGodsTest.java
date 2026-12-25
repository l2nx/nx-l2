/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ForgeOfTheGodsTest {
    private static final int MAGMA_DRAKE = 22_649;
    private static final int NEWBORN = 18_799;
    private static final int UPPER_LEVEL = -3_000;
    private static final int LOWER_LEVEL = -6_000;

    private final NpcAi ai = mock(NpcAi.class);
    private final Death death = mock(Death.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Attackable lavasaurus = mock(Attackable.class);
    private int roll;
    private FixedClockBinding clock;
    private ScriptPlay play;
    private Player killer;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return roll;
            }
        };
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        play = new ScriptPlay(new ForgeOfTheGods(ai, death, spawns, ScriptPlay.timers()));
        killer = play.player();
        when(spawns.spawnNear(anyInt(), any())).thenReturn(lavasaurus);
        play.start();
    }

    @AfterEach
    void close() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{1} kills at height {0}, roll {2}: {3}")
    @CsvSource({
        "-3000, 2, 0, 0",
        "-3000, 3, 20, 18799",
        "-3000, 3, 21, 0",
        "-3000, 6, 20, 18800",
        "-3000, 6, 40, 18799",
        "-3000, 6, 41, 0",
        "-3000, 11, 20, 18801",
        "-3000, 11, 40, 18800",
        "-3000, 16, 20, 18802",
        "-3000, 16, 40, 18801",
        "-3000, 21, 20, 18803",
        "-3000, 21, 40, 18802",
        "-3000, 36, 40, 18800",
        "-6000, 2, 0, 0",
        "-6000, 3, 20, 18801",
        "-6000, 3, 40, 18800",
        "-6000, 6, 20, 18802",
        "-6000, 6, 40, 18801",
        "-6000, 11, 20, 18803",
        "-6000, 11, 40, 18802",
        "-6000, 16, 40, 18803",
        "-6000, 16, 41, 0"
    })
    void lastKill_shouldBringALavasaurus_byHowManyFellAndTheRoll(int height, int kills, int lastRoll, int expected) {
        roll = 99;
        kill(kills - 1, height);
        roll = lastRoll;
        kill(1, height);

        verify(spawns, times(expected == 0 ? 0 : 1)).spawnNear(eq(expected), any());
        verify(spawns, times(expected == 0 ? 0 : 1)).spawnNear(anyInt(), any());
        verify(ai, times(expected == 0 ? 0 : 1)).attack(lavasaurus, killer, 9_999);
    }

    @Test
    void kills_shouldBeForgotten_afterFifteenSeconds() {
        kill(2, UPPER_LEVEL);
        play.pass(Duration.ofSeconds(15));
        kill(2, LOWER_LEVEL);

        verify(spawns, never()).spawnNear(anyInt(), any());
    }

    @Test
    void lavasaurus_shouldLiveAMinute() {
        final Attackable newborn = play.npc(NEWBORN);
        play.spawn(newborn);
        play.pass(Duration.ofSeconds(59));
        verify(death, never()).kill(any(), any());
        play.pass(Duration.ofSeconds(1));

        verify(death).kill(newborn, null);
    }

    private void kill(int times, int height) {
        for (int i = 0; i < times; i++) {
            final Attackable monster = play.npc(MAGMA_DRAKE);
            final Spawn spawn = mock(Spawn.class);
            when(spawn.getZ()).thenReturn(height);
            when(monster.getSpawn()).thenReturn(spawn);
            play.kill(killer, monster);
        }
    }
}
