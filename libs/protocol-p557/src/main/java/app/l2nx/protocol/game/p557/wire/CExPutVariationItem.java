/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** Names one item for the window of augmenting: to augment, or to take the options off and then to do it. */
public record CExPutVariationItem(int exOpcode, int objectId) implements WirePacket {
    public static final int TO_AUGMENT = 0x26;
    public static final int FOR_REMOVAL = 0x3F;
    public static final int REMOVE = 0x40;

    public static CExPutVariationItem decode(int exOpcode, ByteBuf body) {
        return Bodies.parse("CExPutVariationItem", body, in -> new CExPutVariationItem(exOpcode, in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(exOpcode);
        out.writeIntLE(objectId);
    }
}
