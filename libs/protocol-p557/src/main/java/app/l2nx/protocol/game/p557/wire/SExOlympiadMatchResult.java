/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExOlympiadMatchResult(boolean tie, Team winners, Team losers) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0D8);
        out.writeIntLE(1);
        out.writeIntLE(tie ? 1 : 0);
        Wire.writeString(out, winners.members().getFirst().name());
        winners.write(out);
        losers.write(out);
        // Who won each of three rounds, and what both sides get in addition: High Five has neither.
        out.writeZero(3 + 2 * 4);
    }

    /** @param side 1 or 2 */
    public record Team(int side, List<Member> members) {
        private void write(ByteBuf out) {
            out.writeIntLE(side);
            out.writeIntLE(members.size());
            members.forEach(member -> member.write(out));
        }
    }

    @Builder(toBuilder = true)
    public record Member(String name, String clanName, int clanId, int classId, int damage, int points, int pointsWon) {
        private void write(ByteBuf out) {
            Wire.writeString(out, name);
            Wire.writeString(out, clanName);
            out.writeIntLE(clanId);
            out.writeIntLE(classId);
            out.writeLongLE(damage);
            out.writeIntLE(points);
            out.writeIntLE(pointsWon);
            out.writeZero(4);
        }
    }
}
