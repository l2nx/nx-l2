/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestJoinPartyTest {
    private static final String NAME = "Bob";

    private final Player leader = mock(Player.class);
    private final Player invited = mock(Player.class);

    @Test
    void run_shouldShareLootAsTheInvitationSaid_whenThePartyIsGoneBeforeTheAnswer() {
        final Party party = mock(Party.class);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getDistributionType()).thenReturn(PartyDistributionType.BY_TURN);
        when(leader.isInParty()).thenReturn(true);
        when(leader.getParty()).thenReturn(party);
        when(invited.getClient()).thenReturn(mock(GameClient.class));
        when(invited.isVisibleFor(leader)).thenReturn(true);
        when(invited.getActiveRequester(RequestKind.PARTY)).thenReturn(leader);
        final ArgumentCaptor<Party> made = ArgumentCaptor.forClass(Party.class);

        final PartyDistributionType actual = WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class);
                    MockedStatic<BlockList> _ = mockStatic(BlockList.class)) {
                world.when(() -> World.getPlayer(NAME)).thenReturn(invited);
                invite(PartyDistributionType.RANDOM);
                when(leader.isInParty()).thenReturn(false);
                when(leader.getParty()).thenReturn(null);
                accept();
            }
            verify(leader).setParty(made.capture());
            return made.getValue().getDistributionType();
        });

        assertThat(actual).isEqualTo(PartyDistributionType.BY_TURN);
    }

    /** Everybody in the party of a duelist fights, and a duelist cannot be killed. */
    @Test
    void run_shouldLetNobodyJoin_whenThePartyWaitsForADuel() {
        when(invited.getActiveRequester(RequestKind.PARTY)).thenReturn(leader);

        WorldLoopExtension.runInPass(() -> {
            Duels.agree(leader);
            accept();
        });

        verify(leader, never()).setParty(any());
        verify(invited, never()).joinParty(any());
    }

    private void invite(PartyDistributionType asked) {
        final ByteBuf frame = Unpooled.buffer();
        frame.writeCharSequence(NAME, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
        frame.writeIntLE(asked.getId());
        send(new RequestJoinParty(), leader, frame);
    }

    private void accept() {
        send(new RequestAnswerJoinParty(), invited, Unpooled.buffer().writeIntLE(1));
    }

    private static void send(ClientPacket packet, Player sender, ByteBuf frame) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(sender);
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
