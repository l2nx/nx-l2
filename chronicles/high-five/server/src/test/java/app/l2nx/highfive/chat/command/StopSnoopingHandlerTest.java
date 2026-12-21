/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.highfive.chat.Snooping;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class StopSnoopingHandlerTest {
    private static final int SNOOPED = 7;

    private final Player snooper = mock(Player.class);
    private final Player snooped = mock(Player.class);
    private final Snooping snooping = mock(Snooping.class);
    private final StopSnoopingHandler handler = new StopSnoopingHandler(snooping);

    @Test
    void handle_shouldStopListening() {
        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getPlayer(SNOOPED)).thenReturn(snooped);

            handler.handle(snooper, new StopSnooping(SNOOPED));
        }

        verify(snooping).stop(snooper, snooped);
    }

    @Test
    void handle_shouldDoNothing_whenThePlayerIsGone() {
        try (MockedStatic<World> _ = mockStatic(World.class)) {
            handler.handle(snooper, new StopSnooping(SNOOPED));
        }

        verifyNoInteractions(snooping);
    }
}
