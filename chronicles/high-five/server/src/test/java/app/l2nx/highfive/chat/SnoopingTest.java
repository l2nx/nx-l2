/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.chat.view.LineSnooped;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SnoopingTest {
    private static final ChatMessage LINE = ChatMessage.ofServer(ChatType.SHOUT, "Alice", "hi");

    private final Snooping snooping = new Snooping();
    private final Player snooped = mock(Player.class);
    private final Player gm = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);

    @BeforeEach
    void namePlayers() {
        when(snooped.getObjectId()).thenReturn(7);
        when(snooped.getName()).thenReturn("Bob");
        when(gm.getPort()).thenReturn(port);
    }

    @Test
    void forward_shouldShowTheLineInTheWindowOfTheSnoopedPlayerOnly() {
        WorldLoopExtension.runInPass(() -> {
            snooping.start(gm, snooped);
            snooping.forward(snooped, LINE);
        });

        verify(port, never()).emit(LINE);
        verify(port)
                .emit(LineSnooped.builder()
                        .snoopedHandle(7)
                        .snoopedName("Bob")
                        .line(LINE)
                        .build());
    }

    @Test
    void forward_shouldShowNothing_whenTheSnooperStopped() {
        WorldLoopExtension.runInPass(() -> {
            snooping.start(gm, snooped);
            snooping.stop(gm, snooped);
            snooping.forward(snooped, LINE);
        });

        verify(port, never()).emit(any());
    }

    @Test
    void stopAll_shouldEndTheSnoopingOfOneListenerOnly() {
        final Player other = mock(Player.class);
        final ClientPort otherPort = mock(ClientPort.class);
        when(other.getPort()).thenReturn(otherPort);

        WorldLoopExtension.runInPass(() -> {
            snooping.start(gm, snooped);
            snooping.start(other, snooped);
            snooping.stopAll(gm);
            snooping.forward(snooped, LINE);
        });

        verify(port, never()).emit(any());
        verify(otherPort).emit(any(LineSnooped.class));
    }

    @ParameterizedTest(name = "the snooper left: {0}")
    @ValueSource(booleans = {true, false})
    void forward_shouldShowNothing_whenOneOfTheTwoLeftTheWorld(boolean snooperLeft) {
        WorldLoopExtension.runInPass(() -> {
            snooping.start(gm, snooped);
            snooping.forget(snooperLeft ? gm : snooped);
            snooping.forward(snooped, LINE);
        });

        verify(port, never()).emit(any());
    }
}
