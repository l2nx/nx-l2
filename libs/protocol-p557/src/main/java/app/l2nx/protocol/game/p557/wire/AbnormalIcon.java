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
    void write(ByteBuf out) {
        out.writeIntLE(skillId);
        out.writeShortLE(level);
        out.writeShortLE(subLevel);
        // The number of the abnormal type, which the server does not know.
        out.writeIntLE(0);
        // The largest short says that the real number follows.
        if (secondsLeft < Short.MAX_VALUE) {
            out.writeShortLE(secondsLeft);
        } else {
            out.writeShortLE(Short.MAX_VALUE);
            out.writeIntLE(secondsLeft);
        }
    }
}
