/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param onlineId 0 for a member who is not in the game */
@Builder(toBuilder = true)
public record SPledgeShowMemberListAdd(
        String name, int level, int classId, boolean female, int race, int onlineId, int pledgeType)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x5C);
        Wire.writeString(out, name);
        out.writeIntLE(level);
        out.writeIntLE(classId);
        out.writeIntLE(female ? 1 : 0);
        out.writeIntLE(race);
        out.writeIntLE(onlineId);
        out.writeIntLE(pledgeType);
        out.writeByte(0);
    }
}
