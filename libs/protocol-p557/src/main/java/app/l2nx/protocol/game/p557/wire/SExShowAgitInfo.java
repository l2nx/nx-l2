/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExShowAgitInfo(List<Hall> halls) implements WirePacket {
    public SExShowAgitInfo {
        halls = List.copyOf(halls);
    }

    @Builder(toBuilder = true)
    public record Hall(int hallId, String owner, String leader, int kind) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x016);
        out.writeIntLE(halls.size());
        for (Hall hall : halls) {
            out.writeIntLE(hall.hallId());
            Wire.writeString(out, hall.owner());
            Wire.writeString(out, hall.leader());
            out.writeIntLE(hall.kind());
        }
    }
}
