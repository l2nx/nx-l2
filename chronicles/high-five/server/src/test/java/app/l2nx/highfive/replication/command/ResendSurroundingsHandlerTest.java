/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.command;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ResendSurroundingsHandlerTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void handle_shouldResendTheWorld_onlyInTime(boolean inTime) {
        final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        when(player.getClient().getFloodProtectors().admits(PacketLimit.SURROUNDINGS))
                .thenReturn(inTime);

        new ResendSurroundingsHandler().handle(player, ResendSurroundings.INSTANCE);

        verify(player, times(inTime ? 1 : 0)).updateUserInfo();
        verify(player.clientView(), times(inTime ? 1 : 0)).resend();
    }
}
