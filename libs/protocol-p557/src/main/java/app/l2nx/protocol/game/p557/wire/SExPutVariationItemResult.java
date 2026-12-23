/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The item to augment is in the window. No real client has confirmed it. */
public record SExPutVariationItemResult(int objectId, int itemTemplateId) implements WirePacket {
    private static final int SUCCESS = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x54);
        out.writeIntLE(objectId);
        out.writeIntLE(itemTemplateId);
        out.writeIntLE(SUCCESS);
    }
}
