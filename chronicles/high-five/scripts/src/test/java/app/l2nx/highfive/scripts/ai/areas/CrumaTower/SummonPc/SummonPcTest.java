/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.CrumaTower.SummonPc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonPcTest {
    private static final int PORTA = 20_213;

    private final Casting casting = mock(Casting.class);
    private final NpcAi ai = mock(NpcAi.class);

    @ParameterizedTest(name = "{0} away, hated most {1}, roll {2}: calls {3}")
    @CsvSource({
        "100, true, 0, false",
        "101, true, 49, true",
        "101, true, 50, false",
        "300, false, 9, true",
        "300, false, 10, false",
        "301, false, 49, true",
        "301, false, 50, false"
    })
    void monster_shouldCallAnAttacker_byItsDistanceAndTheHate(
            double distance, boolean hatedMost, int roll, boolean calls) {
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
        try (FixedClockBinding _ = FixedClockBinding.bind(
                        new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
                ScriptPlay play = new ScriptPlay(new SummonPc(casting, mock(Movements.class), ai))) {
            final Player attacker = play.player();
            final Attackable porta = play.npc(PORTA);
            when(porta.calculateDistance3D(attacker)).thenReturn(distance);
            when(ai.enemyOf(porta)).thenReturn(hatedMost ? attacker : mock(Player.class));
            when(casting.canCast(any(), any())).thenReturn(true);

            play.attack(attacker, porta, false);

            verify(casting, times(calls ? 1 : 0)).cast(eq(porta), eq(attacker), any());
        }
    }
}
