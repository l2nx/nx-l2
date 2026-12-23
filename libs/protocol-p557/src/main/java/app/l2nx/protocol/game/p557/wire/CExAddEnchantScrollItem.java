/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/**
 * The next scroll goes into the window, which stays open after an enchant.
 *
 * @param objectId the item in the window, 0 for none
 */
public record CExAddEnchantScrollItem(int scrollObjectId, int objectId) implements WirePacket {
    public static final int EX_OPCODE = 0x0E6;

    public static CExAddEnchantScrollItem decode(ByteBuf body) {
        return Bodies.parse(
                "CExAddEnchantScrollItem", body, in -> new CExAddEnchantScrollItem(in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(scrollObjectId);
        out.writeIntLE(objectId);
    }
}
