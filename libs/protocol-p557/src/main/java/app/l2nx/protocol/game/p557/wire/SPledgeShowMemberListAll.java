/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The window of the clan with the members of its main unit; the others follow one by one. */
@Builder(toBuilder = true)
public record SPledgeShowMemberListAll(
        int clanId, int serverId, String name, String leaderName, PledgeState state, List<Member> members)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x5A);
        out.writeIntLE(1);
        out.writeIntLE(clanId);
        out.writeIntLE(serverId);
        out.writeIntLE(0);
        Wire.writeString(out, name);
        Wire.writeString(out, leaderName);
        state.write(out);
        out.writeIntLE(members.size());
        for (Member member : members) {
            Wire.writeString(out, member.name());
            out.writeIntLE(member.level());
            out.writeIntLE(member.classId());
            out.writeIntLE(member.female() ? 1 : 0);
            out.writeIntLE(member.race());
            out.writeIntLE(member.onlineId());
            out.writeIntLE(member.sponsored() ? 1 : 0);
            out.writeByte(0);
        }
    }

    /** @param onlineId 0 for a member who is not in the game */
    @Builder(toBuilder = true)
    public record Member(
            String name, int level, int classId, boolean female, int race, int onlineId, boolean sponsored) {}
}
