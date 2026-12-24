/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The matching room of a command channel. The order of the fields: as the window of the client reads them, not confirmed. */
@Builder(toBuilder = true)
public record SExMpccRoomInfo(
        int id, String title, int lootType, int minLevel, int maxLevel, int maxMembers, int region)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x9B);
        out.writeIntLE(id);
        out.writeIntLE(maxMembers);
        out.writeIntLE(minLevel);
        out.writeIntLE(maxLevel);
        out.writeIntLE(lootType);
        out.writeIntLE(region);
        Wire.writeString(out, title);
    }
}
