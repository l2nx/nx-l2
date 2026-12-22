/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExViewPledgeMemberInfo(
        int pledgeType, String name, String title, int rank, String unitName, String linkedName, int titleColor)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x03F);
        out.writeIntLE(pledgeType);
        Wire.writeString(out, name);
        Wire.writeString(out, title);
        out.writeIntLE(rank);
        Wire.writeString(out, unitName);
        Wire.writeString(out, linkedName);
        out.writeIntLE(titleColor);
    }
}
