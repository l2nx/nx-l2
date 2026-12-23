/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

@Builder
public record SGmViewPledgeInfo(
        String playerName,
        int clanId,
        String name,
        String leaderName,
        PledgeState state,
        List<SPledgeShowMemberListAll.Member> members)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x96);
        out.writeIntLE(0);
        Wire.writeString(out, playerName);
        out.writeIntLE(clanId);
        out.writeIntLE(0);
        Wire.writeString(out, name);
        Wire.writeString(out, leaderName);
        // Not as in the clan window: one field less after the castle, one more after the reputation.
        out.writeIntLE(state.crestId());
        out.writeIntLE(state.level());
        out.writeIntLE(state.castleId());
        out.writeIntLE(state.hideoutId());
        out.writeIntLE(state.fortId());
        out.writeIntLE(state.rank());
        out.writeIntLE(state.reputation());
        out.writeIntLE(0);
        out.writeIntLE(0);
        out.writeIntLE(0);
        out.writeIntLE(state.allyId());
        Wire.writeString(out, state.allyName());
        out.writeIntLE(state.allyCrestId());
        out.writeIntLE(state.atWar() ? 1 : 0);
        out.writeIntLE(0);
        out.writeIntLE(members.size());
        for (SPledgeShowMemberListAll.Member member : members) {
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
}
