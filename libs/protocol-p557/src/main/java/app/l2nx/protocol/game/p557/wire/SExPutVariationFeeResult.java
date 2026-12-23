/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The gemstones are in the window. No real client has confirmed it. */
@Builder(toBuilder = true)
public record SExPutVariationFeeResult(int feeObjectId, int feeTemplateId, long count) implements WirePacket {
    private static final int SUCCESS = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x56);
        out.writeIntLE(feeObjectId);
        out.writeIntLE(feeTemplateId);
        out.writeLongLE(count);
        out.writeZero(Long.BYTES);
        out.writeIntLE(SUCCESS);
    }
}
