/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** What a step in the enchant of a skill costs. No real client has confirmed it. */
@Builder(toBuilder = true)
public record SExEnchantSkillInfoDetail(
        int kind,
        int skillId,
        SExEnchantSkillInfo.Level level,
        long sp,
        int chance,
        int adena,
        int bookTemplateId,
        int books)
        implements WirePacket {
    private static final int ADENA_TEMPLATE = 57;
    private static final int ITEMS = 2;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x5F);
        out.writeIntLE(kind);
        out.writeIntLE(skillId);
        level.write(out);
        out.writeLongLE(sp);
        out.writeIntLE(chance);
        out.writeIntLE(ITEMS);
        out.writeIntLE(ADENA_TEMPLATE);
        out.writeIntLE(adena);
        out.writeIntLE(bookTemplateId);
        out.writeIntLE(books);
    }
}
