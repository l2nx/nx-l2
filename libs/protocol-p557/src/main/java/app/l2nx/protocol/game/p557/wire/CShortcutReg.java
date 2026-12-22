/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * @param kind the number of a {@link Shortcut.Kind}, as the client sent it
 * @param position counted over all pages of 12
 * @param characterType 1 for the player, 2 for its summon
 */
@Builder(toBuilder = true)
public record CShortcutReg(int kind, int position, int id, int level, int subLevel, int characterType)
        implements WirePacket {
    public static final int OPCODE = 0x3D;

    public static CShortcutReg decode(ByteBuf body) {
        return Bodies.parse("CShortcutReg", body, in -> {
            final CShortcutRegBuilder packet = builder().kind(in.readIntLE()).position(in.readIntLE());
            in.skipBytes(1);
            packet.id(in.readIntLE())
                    .level(in.readUnsignedShortLE())
                    .subLevel(in.readUnsignedShortLE())
                    .characterType(in.readIntLE());
            in.skipBytes(2 * 4);
            return packet.build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(kind);
        out.writeIntLE(position);
        out.writeZero(1);
        out.writeIntLE(id);
        out.writeShortLE(level);
        out.writeShortLE(subLevel);
        out.writeIntLE(characterType);
        out.writeZero(2 * 4);
    }
}
