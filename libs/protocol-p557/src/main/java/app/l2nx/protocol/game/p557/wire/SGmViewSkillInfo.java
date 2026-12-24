/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SGmViewSkillInfo(String playerName, List<SSkillList.Entry> skills) implements WirePacket {
    public SGmViewSkillInfo {
        skills = List.copyOf(skills);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x97);
        Wire.writeString(out, playerName);
        out.writeIntLE(skills.size());
        for (SSkillList.Entry skill : skills) {
            out.writeIntLE(skill.passive() ? 1 : 0);
            out.writeShortLE(skill.level());
            out.writeShortLE(skill.subLevel());
            out.writeIntLE(skill.id());
            out.writeByte(skill.disabled() ? 1 : 0);
            out.writeByte(skill.enchantable() ? 1 : 0);
        }
    }
}
