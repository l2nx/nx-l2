/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.StateChange;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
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
class P267StatePacketsTest {
    private final P267StatePackets packets = new P267StatePackets();

    private static Player receiver(List<ServerPacket> received) {
        final Player player = mock(Player.class);
        doAnswer(call -> received.add(call.getArgument(0))).when(player).sendPacket(any(ServerPacket.class));
        return player;
    }

    @Nested
    class OwnState {
        @Test
        void send_shouldShowThePlayerItsWholeState() {
            final Player player = mock(Player.class);
            final ClientPort port = mock(ClientPort.class);
            when(player.controller()).thenReturn(player);
            when(player.getPort()).thenReturn(port);
            when(player.getObjectId()).thenReturn(7);

            WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.OWN_STATE)));

            verify(port).emit(argThat(event -> (event instanceof OwnStateShown state) && (state.handle() == 7)));
        }
    }

    @Nested
    class PlayerStatus {
        @ParameterizedTest(name = "HP bar moved {0}")
        @ValueSource(booleans = {true, false})
        void send_shouldTellThePartyOnly_whenTheHpBarMoved(boolean moved) {
            final List<ServerPacket> own = new ArrayList<>();
            final Player player = receiver(own);
            final Party party = mock(Party.class);
            when(player.getParty()).thenReturn(party);
            when(player.needHpUpdate()).thenReturn(moved);

            WorldLoopExtension.runInPass(() -> packets.send(player, Set.of(StateChange.STATUS)));

            assertThat(own).singleElement().isInstanceOf(StatusUpdate.class);
            verify(party, times(moved ? 1 : 0)).broadcastToPartyMembers(eq(player), any(PartySmallWindowUpdate.class));
        }
    }
}
