/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** @param subPledgeName {@code null} for the main unit */
public record SAskJoinPledge(
        int requestorId, String requestorName, String pledgeName, int pledgeType, String subPledgeName)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x2C);
        out.writeIntLE(requestorId);
        Wire.writeString(out, requestorName);
        Wire.writeString(out, pledgeName);
        out.writeIntLE(pledgeType);
        if (pledgeType != 0) {
            Wire.writeString(out, subPledgeName);
        }
    }
}
