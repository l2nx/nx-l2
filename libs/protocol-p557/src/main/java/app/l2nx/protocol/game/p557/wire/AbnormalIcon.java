/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * The icon of an effect, the same in every list of them.
 *
 * @param secondsLeft -1 for one that does not run out
 */
@Builder(toBuilder = true)
public record AbnormalIcon(int skillId, int level, int subLevel, int secondsLeft) {
    /** The client numbers the abnormal types, and the game does not know the numbers. 0 would be one of them. */
    private static final int NO_ABNORMAL_TYPE = -1;

    void write(ByteBuf out) {
        out.writeIntLE(skillId);
        out.writeShortLE(level);
        out.writeShortLE(subLevel);
        out.writeIntLE(NO_ABNORMAL_TYPE);
        // The largest short says that the real number follows.
        if (secondsLeft < Short.MAX_VALUE) {
            out.writeShortLE(secondsLeft);
        } else {
            out.writeShortLE(Short.MAX_VALUE);
            out.writeIntLE(secondsLeft);
        }
    }
}
