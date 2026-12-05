/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record ExUnnamed333(int unknown1, int unknown2) implements GameClientPacket {
    public static ExUnnamed333 decode(ByteBuf body) {
        return Bodies.parse(
                "ExUnnamed333",
                body,
                in -> ExUnnamed333.builder()
                        .unknown1(in.readIntLE())
                        .unknown2(in.readUnsignedByte())
                        .build());
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_UNNAMED_333.write(out);
        out.writeIntLE(unknown1);
        out.writeByte(unknown2);
    }
}
