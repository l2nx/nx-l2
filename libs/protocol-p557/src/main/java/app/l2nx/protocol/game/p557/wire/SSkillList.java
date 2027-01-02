/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SSkillList(List<Entry> skills) implements WirePacket {
    private static final int NO_REUSE_GROUP = -1;

    public SSkillList {
        skills = List.copyOf(skills);
    }

    /** @param subLevel the enchant, 0 for none */
    @Builder(toBuilder = true)
    public record Entry(int id, int level, int subLevel, boolean passive, boolean disabled, boolean enchantable) {
        void write(ByteBuf out) {
            out.writeIntLE(passive ? 1 : 0);
            out.writeShortLE(level);
            out.writeShortLE(subLevel);
            out.writeIntLE(id);
            out.writeIntLE(NO_REUSE_GROUP);
            out.writeByte(disabled ? 1 : 0);
            out.writeByte(enchantable ? 1 : 0);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x5F);
        out.writeIntLE(skills.size());
        skills.forEach(skill -> skill.write(out));
        // The skill just learned.
        out.writeZero(4);
    }
}
