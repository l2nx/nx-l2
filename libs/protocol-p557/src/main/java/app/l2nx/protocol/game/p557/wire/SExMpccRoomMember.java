/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** Everybody in the matching room of a command channel. */
public record SExMpccRoomMember(int viewerStanding, List<MpccRoomMember> members) implements WirePacket {
    public SExMpccRoomMember {
        members = List.copyOf(members);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0xA0);
        out.writeIntLE(viewerStanding);
        out.writeIntLE(members.size());
        members.forEach(member -> member.write(out));
    }
}
