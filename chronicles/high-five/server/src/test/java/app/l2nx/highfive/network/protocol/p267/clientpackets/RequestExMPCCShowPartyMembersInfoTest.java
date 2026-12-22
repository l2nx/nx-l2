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
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExMPCCShowPartyMemberInfo;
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
class RequestExMPCCShowPartyMembersInfoTest {
    private static final int LEADER = 268_439_120;

    @ParameterizedTest(name = "in the same command channel: {0}")
    @ValueSource(booleans = {true, false})
    void run_shouldShowAParty_onlyOfTheOwnChannel(boolean sameChannel) {
        final CommandChannel channel = mock(CommandChannel.class);
        final Player player = memberOf(channel);
        final Player leader = memberOf(sameChannel ? channel : mock(CommandChannel.class));

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getPlayer(LEADER)).thenReturn(leader);
            Packets.send(player, new RequestExMPCCShowPartyMembersInfo(), LEADER);
        }

        verify(player, times(sameChannel ? 1 : 0)).sendPacket(any(ExMPCCShowPartyMemberInfo.class));
    }

    private static Player memberOf(CommandChannel channel) {
        final Party party = mock(Party.class);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
        final Player player = mock(Player.class);
        when(player.getParty()).thenReturn(party);
        return player;
    }
}
