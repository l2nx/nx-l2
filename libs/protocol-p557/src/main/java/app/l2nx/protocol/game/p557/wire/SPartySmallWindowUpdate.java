/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The bars, the level, the class and the vitality of a member. The packet can leave out what has not changed; it is written whole. */
@Builder(toBuilder = true)
public record SPartySmallWindowUpdate(
        int objectId, int cp, int maxCp, int hp, int maxHp, int mp, int maxMp, int level, int classId, int vitality)
        implements WirePacket {
    /** One bit for each number that follows; the one of the vitality is not next to the others. */
    private static final int ALL_NINE = 0x2FF;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x52);
        out.writeIntLE(objectId);
        out.writeShortLE(ALL_NINE);
        out.writeIntLE(cp);
        out.writeIntLE(maxCp);
        out.writeIntLE(hp);
        out.writeIntLE(maxHp);
        out.writeIntLE(mp);
        out.writeIntLE(maxMp);
        out.writeByte(level);
        out.writeShortLE(classId);
        out.writeIntLE(vitality);
    }
}
