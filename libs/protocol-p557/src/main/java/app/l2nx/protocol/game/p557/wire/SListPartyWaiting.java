/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** One page of the party matching rooms. No real client confirms it. */
public record SListPartyWaiting(int total, List<Room> rooms) implements WirePacket {
    public SListPartyWaiting {
        rooms = List.copyOf(rooms);
    }

    @Builder(toBuilder = true)
    public record Room(
            int id,
            String title,
            int region,
            int minLevel,
            int maxLevel,
            int maxMembers,
            String ownerName,
            List<Member> members) {
        public Room {
            members = List.copyOf(members);
        }
    }

    public record Member(int classId, String name) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x9C);
        out.writeIntLE(total);
        out.writeIntLE(rooms.size());
        for (Room room : rooms) {
            out.writeIntLE(room.id());
            Wire.writeString(out, room.title());
            out.writeIntLE(room.region());
            out.writeIntLE(room.minLevel());
            out.writeIntLE(room.maxLevel());
            out.writeIntLE(room.maxMembers());
            Wire.writeString(out, room.ownerName());
            out.writeIntLE(room.members().size());
            for (Member member : room.members()) {
                out.writeIntLE(member.classId());
                Wire.writeString(out, member.name());
            }
        }
        // Meaning unknown.
        out.writeIntLE(0);
        out.writeIntLE(0);
    }
}
