/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Slaves;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SlavesTest {
    private static final int WATCHMAN = 22_320;
    private static final int SLAVE = 22_322;

    private final Hellbound hellbound = mock(Hellbound.class);
    private final Spawns spawns = mock(Spawns.class);

    @ParameterizedTest(name = "on level {0}: without slaves {1}")
    @CsvSource({"1, false", "4, false", "5, true"})
    void watchman_shouldComeWithoutSlaves_fromTheFifthLevelOn(int level, boolean alone) {
        when(hellbound.level()).thenReturn(level);
        try (ScriptPlay play = play()) {
            final Attackable watchman = play.npc(WATCHMAN);
            play.spawn(watchman);

            verify(spawns, times(alone ? 1 : 0)).dismissMinions(watchman);
        }
    }

    @ParameterizedTest(name = "on level {0}: trust {1} times")
    @CsvSource({"0, 0", "1, 1", "2, 1", "3, 0"})
    void slave_shouldBeFreed_andBringTrustOnTheFirstLevels(int level, int trusted) {
        when(hellbound.level()).thenReturn(level);
        try (ScriptPlay play = play()) {
            final Attackable watchman = play.npc(WATCHMAN);
            final Attackable slave = play.npc(SLAVE);
            final Attackable deadSlave = play.npc(SLAVE);
            when(deadSlave.isDead()).thenReturn(true);
            doReturn(List.of(slave, deadSlave)).when(spawns).minionsOf(watchman);

            play.kill(play.player(), watchman);

            verify(hellbound, times(trusted)).addTrustUnrated(10);
            verify(spawns, never()).despawn(any());
            play.pass(Duration.ofSeconds(slave.getTemplate().getCorpseTime()));
            verify(spawns).despawn(slave);
            verify(spawns, never()).despawn(deadSlave);
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(new Slaves(
                mock(Death.class),
                hellbound,
                mock(Movements.class),
                mock(NpcAi.class),
                spawns,
                mock(Speech.class),
                ScriptPlay.timers()));
    }
}
