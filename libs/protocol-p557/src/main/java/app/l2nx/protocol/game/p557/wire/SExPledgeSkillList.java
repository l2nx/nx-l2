/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** The skills of the clan and of its units. The layout is that of the reference server, no frame of it was recorded. */
public record SExPledgeSkillList(List<Skill> skills, List<SubunitSkill> subunitSkills) implements WirePacket {
    public SExPledgeSkillList {
        skills = List.copyOf(skills);
        subunitSkills = List.copyOf(subunitSkills);
    }

    public record Skill(int id, int level, int subLevel) {
        private void write(ByteBuf out) {
            out.writeIntLE(id);
            out.writeShortLE(level);
            out.writeShortLE(subLevel);
        }
    }

    public record SubunitSkill(int subunit, Skill skill) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x3A);
        out.writeIntLE(skills.size());
        out.writeIntLE(subunitSkills.size());
        for (Skill skill : skills) {
            skill.write(out);
        }
        for (SubunitSkill skill : subunitSkills) {
            out.writeIntLE(skill.subunit());
            skill.skill().write(out);
        }
    }
}
