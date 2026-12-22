/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SPledgeShowMemberListUpdate(
        String name,
        int level,
        int classId,
        boolean female,
        int race,
        int objectId,
        int pledgeType,
        boolean sponsored,
        boolean online)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x5B);
        Wire.writeString(out, name);
        out.writeIntLE(level);
        out.writeIntLE(classId);
        out.writeIntLE(female ? 1 : 0);
        out.writeIntLE(race);
        out.writeIntLE(objectId);
        out.writeIntLE(pledgeType);
        out.writeIntLE(sponsored ? 1 : 0);
        out.writeByte(online ? 1 : 0);
    }
}
