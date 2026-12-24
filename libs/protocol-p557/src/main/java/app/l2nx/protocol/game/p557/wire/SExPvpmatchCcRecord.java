/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** @param phase 0 before a match, 1 in it, 2 after it */
public record SExPvpmatchCcRecord(int phase, List<Score> scores) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x08A);
        out.writeIntLE(phase);
        out.writeIntLE(scores.size());
        for (Score score : scores) {
            Wire.writeString(out, score.name());
            out.writeIntLE(score.points());
        }
    }

    public record Score(String name, int points) {}
}
