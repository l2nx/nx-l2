/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** @param leaderName {@code null} for a subunit nobody leads */
public record SExSubpledgeUpdated(int pledgeType, String name, String leaderName) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x041);
        out.writeIntLE(1);
        out.writeIntLE(pledgeType);
        Wire.writeString(out, name);
        Wire.writeString(out, leaderName);
    }
}
