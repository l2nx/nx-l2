/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The level of a seed and the two items its crop is sold for. */
public record SeedTraits(int level, int reward1, int reward2) {
    void write(ByteBuf out) {
        out.writeIntLE(level);
        writeRewards(out);
    }

    void writeRewards(ByteBuf out) {
        out.writeByte(1);
        out.writeIntLE(reward1);
        out.writeByte(1);
        out.writeIntLE(reward2);
    }
}
