/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The answer to the server's ping: its token echoed. */
@Builder(toBuilder = true)
public record NetPing(int token, int unknown1, int unknown2) implements GameClientPacket {
    public static NetPing decode(ByteBuf body) {
        return Bodies.parse(
                "NetPing",
                body,
                in -> NetPing.builder()
                        .token(in.readIntLE())
                        .unknown1(in.readIntLE())
                        .unknown2(in.readIntLE())
                        .build());
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.NET_PING.opcode());
        out.writeIntLE(token);
        out.writeIntLE(unknown1);
        out.writeIntLE(unknown2);
    }
}
