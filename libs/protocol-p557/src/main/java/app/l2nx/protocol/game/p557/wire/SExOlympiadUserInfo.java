/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExOlympiadUserInfo(
        int side, int objectId, String name, int classId, int hp, int maxHp, int cp, int maxCp) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x07B);
        out.writeByte(side);
        out.writeIntLE(objectId);
        Wire.writeString(out, name);
        out.writeIntLE(classId);
        out.writeIntLE(hp);
        out.writeIntLE(maxHp);
        out.writeIntLE(cp);
        out.writeIntLE(maxCp);
    }
}
