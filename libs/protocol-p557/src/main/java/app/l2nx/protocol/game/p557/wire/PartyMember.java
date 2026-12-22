/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * A member in the window of the party.
 *
 * @param summon {@code null} without one
 */
@Builder(toBuilder = true)
public record PartyMember(
        int objectId,
        String name,
        boolean premium,
        int cp,
        int maxCp,
        int hp,
        int maxHp,
        int mp,
        int maxMp,
        int vitality,
        int level,
        int classId,
        int race,
        PartySummon summon) {
    /** @param unknown a byte of unknown meaning: 1 in the whole window, 0 for one who joins */
    void write(ByteBuf out, int unknown) {
        out.writeIntLE(objectId);
        // The last number marks a deputy of the leader, whom this server does not know.
        Wire.writeString(out, name + (premium ? ";1;0" : ";0;0"));
        out.writeIntLE(cp);
        out.writeIntLE(maxCp);
        out.writeIntLE(hp);
        out.writeIntLE(maxHp);
        out.writeIntLE(mp);
        out.writeIntLE(maxMp);
        out.writeIntLE(vitality);
        out.writeByte(level);
        out.writeShortLE(classId);
        out.writeByte(unknown);
        out.writeShortLE(race);
        // Meaning unknown.
        out.writeIntLE(0);
    }
}
