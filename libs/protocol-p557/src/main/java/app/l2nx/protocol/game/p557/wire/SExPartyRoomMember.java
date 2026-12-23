/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** Everybody in the room of the viewer. No real client confirms it. */
public record SExPartyRoomMember(int viewerStanding, List<RoomMember> members) implements WirePacket {
    public SExPartyRoomMember {
        members = List.copyOf(members);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x08);
        out.writeIntLE(viewerStanding);
        out.writeIntLE(members.size());
        members.forEach(member -> member.write(out));
    }
}
