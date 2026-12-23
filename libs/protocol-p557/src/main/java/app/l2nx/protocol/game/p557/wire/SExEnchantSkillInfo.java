/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** What a skill can be enchanted to. No real client has confirmed it. */
@Builder(toBuilder = true)
public record SExEnchantSkillInfo(int skillId, Level level, boolean last, List<Level> steps) implements WirePacket {
    public SExEnchantSkillInfo {
        steps = List.copyOf(steps);
    }

    /** @param subLevel the enchant, 1,000 a route */
    public record Level(int level, int subLevel) {
        void write(ByteBuf out) {
            out.writeShortLE(level);
            out.writeShortLE(subLevel);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x2A);
        out.writeIntLE(skillId);
        level.write(out);
        out.writeIntLE(last ? 0 : 1);
        out.writeIntLE(level.subLevel() > 0 ? 1 : 0);
        out.writeIntLE(steps.size());
        steps.forEach(step -> step.write(out));
    }
}
