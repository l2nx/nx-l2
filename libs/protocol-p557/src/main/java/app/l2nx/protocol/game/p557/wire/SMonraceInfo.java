/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The codes are -1 and 0 before a race, 0 and 15322 at its start, 13765 and -1 at its end. */
public record SMonraceInfo(int firstCode, int secondCode, List<Runner> runners) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xE3);
        out.writeIntLE(firstCode);
        out.writeIntLE(secondCode);
        out.writeIntLE(runners.size());
        runners.forEach(runner -> runner.write(out));
    }

    /** @param speeds one for each of the twenty parts of the way, none outside of a start */
    @Builder(toBuilder = true)
    public record Runner(
            int objectId,
            int npcTemplateId,
            int startX,
            int endX,
            int y,
            int z,
            double height,
            double radius,
            List<Integer> speeds) {
        private static final int NPC_ID_OFFSET = 1_000_000;
        private static final int PARTS = 20;

        private void write(ByteBuf out) {
            out.writeIntLE(objectId);
            out.writeIntLE(npcTemplateId + NPC_ID_OFFSET);
            out.writeIntLE(startX);
            out.writeIntLE(y);
            out.writeIntLE(z);
            out.writeIntLE(endX);
            out.writeIntLE(y);
            out.writeIntLE(z);
            out.writeDoubleLE(height);
            out.writeDoubleLE(radius);
            out.writeIntLE(120);
            if (speeds.isEmpty()) {
                out.writeZero(PARTS);
            } else {
                speeds.forEach(out::writeByte);
            }
            out.writeZero(2 * Integer.BYTES);
        }
    }
}
