/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;

/** Sends a packet as its client does: written to a frame, decoded, run in a pass. No flood limit is reached. */
final class Packets {
    private Packets() {}

    /** @param fields ints, bytes and strings in the order of the frame */
    static void send(Player player, ClientPacket packet, Object... fields) {
        send(mock(FloodProtectors.class, _ -> true), player, packet, fields);
    }

    /** As {@link #send}, by a client that has used the limit up. */
    static void sendOver(PacketLimit limit, Player player, ClientPacket packet, Object... fields) {
        final FloodProtectors limits = mock(FloodProtectors.class, _ -> true);
        when(limits.admits(limit)).thenReturn(false);
        send(limits, player, packet, fields);
    }

    private static void send(FloodProtectors limits, Player player, ClientPacket packet, Object... fields) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        when(client.getFloodProtectors()).thenReturn(limits);
        final ByteBuf frame = Unpooled.buffer();
        for (Object field : fields) {
            switch (field) {
                case Integer number -> frame.writeIntLE(number);
                case Byte number -> frame.writeByte(number);
                case String text -> {
                    frame.writeCharSequence(text, StandardCharsets.UTF_16LE);
                    frame.writeShortLE(0);
                }
                default -> throw new IllegalArgumentException(field.toString());
            }
        }

        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        WorldLoopExtension.runInPass(packet::run);
    }
}
