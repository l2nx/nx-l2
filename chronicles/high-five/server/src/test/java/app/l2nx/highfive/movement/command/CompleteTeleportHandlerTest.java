/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.GameContexts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CompleteTeleportHandlerTest {
    private final Player player = mock(Player.class);
    private final CompleteTeleportHandler handler = new CompleteTeleportHandler();

    @Test
    void context_shouldBeThePlayerInTheWorld() {
        assertThat(handler.context()).isSameAs(GameContexts.WORLD);
    }

    @Test
    void handle_shouldEndTheTeleport() {
        when(player.isTeleporting()).thenReturn(true);
        when(player.isOnline()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> handler.handle(player, new CompleteTeleport()));

        verify(player).onTeleported();
        verify(player).updateUserInfo();
    }

    @Test
    void handle_shouldEndNoTeleport_whenThePlayerIsNotTeleported() {
        WorldLoopExtension.runInPass(() -> handler.handle(player, new CompleteTeleport()));

        verify(player, never()).onTeleported();
        verify(player).updateUserInfo();
    }
}
