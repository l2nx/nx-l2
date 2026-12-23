/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CGiveNickname(String target, String title) implements WirePacket {
    public static final int OPCODE = 0x0B;

    public static CGiveNickname decode(ByteBuf body) {
        return Bodies.parse("CGiveNickname", body, in -> new CGiveNickname(Wire.readString(in), Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, target);
        Wire.writeString(out, title);
    }
}
