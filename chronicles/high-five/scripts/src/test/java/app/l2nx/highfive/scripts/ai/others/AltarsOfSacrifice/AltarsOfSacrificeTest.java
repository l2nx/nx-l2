/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.AltarsOfSacrifice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AltarsOfSacrificeTest {
    private static final int ALTARS_WITH_A_BOSS = 12;
    private static final Duration TURN = Duration.ofHours(4);

    private final Spawns spawns = mock(Spawns.class);
    private final List<Npc> bosses = new ArrayList<>();

    @Test
    void altars_shouldHaveTheirBossesByTurns_butKeepOneThatIsFought() {
        try (ScriptPlay play = new ScriptPlay(new AltarsOfSacrifice(spawns, ScriptPlay.timers()))) {
            when(spawns.spawnOnTheGround(anyInt(), any())).thenAnswer(call -> {
                final Npc boss = play.npc(call.getArgument(0));
                bosses.add(boss);
                return boss;
            });
            play.start();
            assertThat(bosses).isEmpty();

            play.pass(TURN);
            assertThat(bosses).hasSize(ALTARS_WITH_A_BOSS);

            final Npc fought = bosses.getFirst();
            when(fought.isInCombat()).thenReturn(true);
            play.pass(TURN);
            verify(spawns, times(ALTARS_WITH_A_BOSS - 1)).despawn(any());
            verify(spawns, never()).despawn(fought);

            when(fought.isInCombat()).thenReturn(false);
            play.pass(Duration.ofSeconds(5));
            verify(spawns).despawn(fought);

            play.pass(TURN);
            assertThat(bosses).hasSize(2 * ALTARS_WITH_A_BOSS);
        }
    }
}
