/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.combat.SceneProtection;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DeathTest {
    private final Death death = new Death();
    private final Player player = mock(Player.class);

    @Test
    void protection_shouldLeaveWhatElseMakesThePlayerInvulnerable() {
        WorldLoopExtension.runInPass(() -> {
            death.protect(player);
            assertThat(SceneProtection.isOn(player)).isTrue();

            death.unprotect(player);

            assertThat(SceneProtection.isOn(player)).isFalse();
        });
        verify(player, never()).setInvul(anyBoolean());
    }
}
