/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/** The skills on cooldown. */
public record SSkillCoolTime(List<Entry> skills) implements WirePacket {
    public SSkillCoolTime {
        skills = List.copyOf(skills);
    }

    @Builder(toBuilder = true)
    public record Entry(int id, int level, int wholeSeconds, int leftSeconds) {}

    public static SSkillCoolTime read(ByteBuf body) {
        return Bodies.parse("SSkillCoolTime", body, in -> {
            final int count = in.readIntLE();
            final List<Entry> skills = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                skills.add(Entry.builder()
                        .id(in.readIntLE())
                        .level(in.readIntLE())
                        .wholeSeconds(in.readIntLE())
                        .leftSeconds(in.readIntLE())
                        .build());
            }
            return new SSkillCoolTime(skills);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xC7);
        out.writeIntLE(skills.size());
        for (Entry skill : skills) {
            out.writeIntLE(skill.id());
            out.writeIntLE(skill.level());
            out.writeIntLE(skill.wholeSeconds());
            out.writeIntLE(skill.leftSeconds());
        }
    }
}
