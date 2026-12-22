/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.protocol.p267.serverpackets.L2FriendSay;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestSendFriendMsgTest {
    @ParameterizedTest(name = "banned from the chat: {0}")
    @ValueSource(booleans = {true, false})
    void run_shouldReachTheFriend_onlyWhenThePlayerMayTalk(boolean banned) {
        final Player player = mock(Player.class);
        when(player.isChatBanned()).thenReturn(banned);
        final Player friend = mock(Player.class);
        when(friend.isFriend(player.getObjectId())).thenReturn(true);

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getPlayer("Bob")).thenReturn(friend);
            Packets.send(player, new RequestSendFriendMsg(), "Hello", "Bob");
        }

        verify(friend, times(banned ? 0 : 1)).sendPacket(any(L2FriendSay.class));
    }
}
