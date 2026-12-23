/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** One party of the command channel. No real client confirms it. */
public record SExMpccShowPartyMemberInfo(List<Member> members) implements WirePacket {
    public SExMpccShowPartyMemberInfo {
        members = List.copyOf(members);
    }

    public record Member(String name, int objectId, int classId) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x4C);
        out.writeIntLE(members.size());
        for (Member member : members) {
            Wire.writeString(out, member.name());
            out.writeIntLE(member.objectId());
            out.writeIntLE(member.classId());
        }
    }
}
