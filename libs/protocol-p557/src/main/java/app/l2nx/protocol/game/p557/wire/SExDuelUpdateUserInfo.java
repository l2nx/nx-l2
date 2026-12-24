/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** How somebody of the other side stands. */
@Builder(toBuilder = true)
public record SExDuelUpdateUserInfo(
        String name, int objectId, int classId, int level, int hp, int maxHp, int mp, int maxMp, int cp, int maxCp)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x051);
        Wire.writeString(out, name);
        out.writeIntLE(objectId);
        out.writeIntLE(classId);
        out.writeIntLE(level);
        out.writeIntLE(hp);
        out.writeIntLE(maxHp);
        out.writeIntLE(mp);
        out.writeIntLE(maxMp);
        out.writeIntLE(cp);
        out.writeIntLE(maxCp);
    }
}
