/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** One page of the matching rooms of command channels. The order of the fields: as the window of the client reads them, not confirmed. */
public record SExListMpccWaiting(int page, List<Room> rooms) implements WirePacket {
    public SExListMpccWaiting {
        rooms = List.copyOf(rooms);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x9C);
        out.writeIntLE(page);
        out.writeIntLE(rooms.size());
        for (Room room : rooms) {
            out.writeIntLE(room.id);
            Wire.writeString(out, room.title);
            out.writeIntLE(room.region);
            out.writeIntLE(room.minLevel);
            out.writeIntLE(room.maxLevel);
            out.writeIntLE(room.memberCount);
            out.writeIntLE(room.maxMembers);
            Wire.writeString(out, room.leaderName);
        }
    }

    @Builder(toBuilder = true)
    public record Room(
            int id,
            String title,
            int region,
            int minLevel,
            int maxLevel,
            int memberCount,
            int maxMembers,
            String leaderName) {}
}
