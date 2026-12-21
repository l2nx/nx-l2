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

public record SNewCharacterSuccess(List<Template> templates) implements WirePacket {
    // The client only shows the bounds next to the value.
    private static final int MAX_STAT = 99;
    private static final int MIN_STAT = 1;
    private static final int TEMPLATE_BYTES = (2 + (6 * 3)) * Integer.BYTES;

    public SNewCharacterSuccess {
        templates = List.copyOf(templates);
    }

    @Builder(toBuilder = true)
    public record Template(
            int race,
            int classId,
            int strength,
            int dexterity,
            int constitution,
            int intelligence,
            int wit,
            int mentality) {}

    public static SNewCharacterSuccess read(ByteBuf body) {
        return Bodies.parse("SNewCharacterSuccess", body, in -> {
            final int count = Bodies.count(in.readIntLE(), in, TEMPLATE_BYTES);
            final List<Template> templates = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                templates.add(Template.builder()
                        .race(in.readIntLE())
                        .classId(in.readIntLE())
                        .strength(readStat(in))
                        .dexterity(readStat(in))
                        .constitution(readStat(in))
                        .intelligence(readStat(in))
                        .wit(readStat(in))
                        .mentality(readStat(in))
                        .build());
            }
            return new SNewCharacterSuccess(templates);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x0D);
        out.writeIntLE(templates.size());
        for (Template template : templates) {
            out.writeIntLE(template.race());
            out.writeIntLE(template.classId());
            writeStat(out, template.strength());
            writeStat(out, template.dexterity());
            writeStat(out, template.constitution());
            writeStat(out, template.intelligence());
            writeStat(out, template.wit());
            writeStat(out, template.mentality());
        }
    }

    private static int readStat(ByteBuf in) {
        in.skipBytes(Integer.BYTES);
        final int value = in.readIntLE();
        in.skipBytes(Integer.BYTES);
        return value;
    }

    private static void writeStat(ByteBuf out, int value) {
        out.writeIntLE(MAX_STAT);
        out.writeIntLE(value);
        out.writeIntLE(MIN_STAT);
    }
}
