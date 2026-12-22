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
    public record Entry(int id, int level, int subLevel, boolean passive, boolean disabled, boolean enchantable) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x5F);
        out.writeIntLE(skills.size());
        for (Entry skill : skills) {
            out.writeIntLE(skill.passive() ? 1 : 0);
            out.writeShortLE(skill.level());
            out.writeShortLE(skill.subLevel());
            out.writeIntLE(skill.id());
            out.writeIntLE(NO_REUSE_GROUP);
            out.writeByte(skill.disabled() ? 1 : 0);
            out.writeByte(skill.enchantable() ? 1 : 0);
        }
        // The skill just learned.
        out.writeZero(4);
    }
}
