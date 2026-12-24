/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/**
 * A row of actions under one button, the same in both directions.
 *
 * @param id 0 for one the client has just made
 */
@Builder(toBuilder = true)
public record Macro(int id, String name, String description, String acronym, int icon, List<Step> steps) {
    // Enough for the server to answer a text that is too long.
    private static final int MAX_TEXT = 512;

    public Macro {
        steps = List.copyOf(steps);
    }

    /**
     * @param first a skill, an action or a page of shortcuts, by type
     * @param text what the player typed, {@code null} for none
     */
    @Builder(toBuilder = true)
    public record Step(int type, int first, int second, String text) {}

    static Macro read(ByteBuf in) {
        final MacroBuilder macro = builder()
                .id(in.readIntLE())
                .name(Wire.readString(in, MAX_TEXT))
                .description(Wire.readString(in, MAX_TEXT))
                .acronym(Wire.readString(in, MAX_TEXT))
                .icon(in.readIntLE());
        final int count = in.readUnsignedByte();
        final List<Step> steps = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            // The number of the step, which its place in the list gives.
            in.skipBytes(1);
            steps.add(Step.builder()
                    .type(in.readUnsignedByte())
                    .first(in.readIntLE())
                    .second(in.readByte())
                    .text(Wire.readString(in, MAX_TEXT))
                    .build());
        }
        return macro.steps(steps).build();
    }

    void write(ByteBuf out) {
        out.writeIntLE(id);
        Wire.writeString(out, name);
        Wire.writeString(out, description);
        Wire.writeString(out, acronym);
        out.writeIntLE(icon);
        out.writeByte(steps.size());
        for (int i = 0; i < steps.size(); i++) {
            final Step step = steps.get(i);
            out.writeByte(i + 1);
            out.writeByte(step.type());
            out.writeIntLE(step.first());
            out.writeByte(step.second());
            Wire.writeString(out, step.text());
        }
    }
}
