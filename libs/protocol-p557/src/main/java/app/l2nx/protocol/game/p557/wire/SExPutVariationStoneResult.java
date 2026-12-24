/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The life stone is in the window, which asks for gemstones now. No real client has confirmed it. */
@Builder(toBuilder = true)
public record SExPutVariationStoneResult(int stoneObjectId, int stoneTemplateId, int feeTemplateId, long feeCount)
        implements WirePacket {
    private static final int SUCCESS = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x55);
        out.writeIntLE(stoneObjectId);
        out.writeIntLE(stoneTemplateId);
        out.writeIntLE(feeTemplateId);
        out.writeLongLE(feeCount);
        out.writeIntLE(SUCCESS);
    }
}
