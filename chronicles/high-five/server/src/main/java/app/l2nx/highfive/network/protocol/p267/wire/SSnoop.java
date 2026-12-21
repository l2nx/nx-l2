/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p267.ChatChannel;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SSnoop(int snoopedId, String snoopedName, int unknown1, ChatChannel channel, String speaker, String text)
        implements WirePacket {
    public static SSnoop read(ByteBuf body) {
        return Bodies.parse("SSnoop", body, in -> {
            final SSnoopBuilder packet = SSnoop.builder()
                    .snoopedId(in.readIntLE())
                    .snoopedName(Wire.readString(in))
                    .unknown1(in.readIntLE());
            final int code = in.readIntLE();
            final ChatChannel channel = ChatChannel.of(code);
            if (channel == null) {
                throw new PacketDecodeException("Unknown SSnoop channel " + code);
            }
            return packet.channel(channel)
                    .speaker(Wire.readString(in))
                    .text(Wire.readString(in))
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xDB);
        out.writeIntLE(snoopedId);
        Wire.writeString(out, snoopedName);
        out.writeIntLE(unknown1);
        out.writeIntLE(channel.code());
        Wire.writeString(out, speaker);
        Wire.writeString(out, text);
    }
}
