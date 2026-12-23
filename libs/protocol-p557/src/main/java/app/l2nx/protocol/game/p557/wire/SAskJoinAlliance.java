/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record SAskJoinAlliance(int requestorId, String allyName, String requestorName) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xBB);
        out.writeIntLE(requestorId);
        Wire.writeString(out, allyName);
        Wire.writeString(out, null);
        Wire.writeString(out, requestorName);
    }
}
