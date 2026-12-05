/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record RequestBRVersion(int unknown1) implements GameClientPacket {
    public static RequestBRVersion decode(ByteBuf body) {
        return Bodies.parse("RequestBRVersion", body, in -> new RequestBRVersion(in.readUnsignedByte()));
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_BR_VERSION.write(out);
        out.writeByte(unknown1);
    }
}
