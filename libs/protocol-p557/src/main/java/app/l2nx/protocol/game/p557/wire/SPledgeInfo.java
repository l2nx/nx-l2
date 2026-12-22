/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record SPledgeInfo(int serverId, int clanId, String name, String allianceName) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x89);
        out.writeIntLE(serverId);
        out.writeIntLE(clanId);
        Wire.writeString(out, name);
        Wire.writeString(out, allianceName);
    }
}
