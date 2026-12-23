/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

public record SExSubjobInfo(int classId, int race, List<Subjob> subjobs) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0ED);
        // Why it is sent: nothing the client has to say about it.
        out.writeByte(0);
        out.writeIntLE(classId);
        out.writeIntLE(race);
        out.writeIntLE(subjobs.size());
        for (Subjob subjob : subjobs) {
            out.writeIntLE(subjob.index());
            out.writeIntLE(subjob.classId());
            out.writeIntLE(subjob.level());
            out.writeByte(subjob.kind().value);
        }
    }

    public record Subjob(int index, int classId, int level, Kind kind) {}

    public enum Kind {
        BASE(0),
        SUBCLASS(2);

        private final int value;

        Kind(int value) {
            this.value = value;
        }
    }
}
