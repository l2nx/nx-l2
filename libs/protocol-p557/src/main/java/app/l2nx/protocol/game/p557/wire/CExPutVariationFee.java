/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** Puts the gemstones into the window of augmenting. */
@Builder(toBuilder = true)
public record CExPutVariationFee(int objectId, int stoneObjectId, int feeObjectId, long feeCount)
        implements WirePacket {
    public static final int EX_OPCODE = 0x28;

    public static CExPutVariationFee decode(ByteBuf body) {
        return Bodies.parse(
                "CExPutVariationFee",
                body,
                in -> new CExPutVariationFee(in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readLongLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(objectId);
        out.writeIntLE(stoneObjectId);
        out.writeIntLE(feeObjectId);
        out.writeLongLE(feeCount);
    }
}
