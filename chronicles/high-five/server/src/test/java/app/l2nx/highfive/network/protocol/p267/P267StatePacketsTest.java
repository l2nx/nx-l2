/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StaticObjectInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.StateChange;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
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
    class DoorAppearance {
        @ParameterizedTest(name = "castle door {0}")
        @ValueSource(booleans = {true, false})
        void send_shouldMakeADoorTargetable_forGmsAndForAllAtACastle(boolean castle) {
            final Door door = mock(Door.class, RETURNS_DEEP_STUBS);
            if (!castle) {
                when(door.getCastle()).thenReturn(null);
            } else {
                when(door.getCastle().getResidenceId()).thenReturn(1);
            }
            when(door.getFort()).thenReturn(null);
            final List<ServerPacket> toGm = new ArrayList<>();
            final List<ServerPacket> toPlayer = new ArrayList<>();
            final Player gm = receiver(toGm);
            final Player player = receiver(toPlayer);
            when(gm.isGM()).thenReturn(true);
            doAnswer(call -> {
                        final Consumer<Player> action = call.getArgument(0);
                        action.accept(gm);
                        action.accept(player);
                        return null;
                    })
                    .when(door)
                    .forEachViewer(any());
            final String forAll = hex(new StaticObjectInfo(door, true));
            final String untargetable = hex(new StaticObjectInfo(door, false));

            WorldLoopExtension.runInPass(() -> packets.send(door, Set.of(StateChange.APPEARANCE)));

            assertThat(untargetable).isNotEqualTo(forAll);
            assertThat(hex(toGm.getFirst())).isEqualTo(forAll);
            assertThat(hex(toPlayer.getFirst())).isEqualTo(castle ? forAll : untargetable);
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

    private static String hex(ServerPacket packet) {
        final ByteBuf frame = packet.serialize(mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT);
        try {
            return ByteBufUtil.hexDump(frame);
        } finally {
            frame.release();
        }
    }
}
