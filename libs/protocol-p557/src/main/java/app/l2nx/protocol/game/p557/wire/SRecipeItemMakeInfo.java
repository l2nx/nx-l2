/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The layout is that of a reference server, no client has confirmed it. */
@Builder(toBuilder = true)
public record SRecipeItemMakeInfo(int recipeId, int kind, int mp, int maxMp, boolean succeeded) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xDD);
        out.writeIntLE(recipeId);
        out.writeIntLE(kind);
        out.writeIntLE(mp);
        out.writeIntLE(maxMp);
        out.writeIntLE(succeeded ? 1 : 0);
        // No offering for a better chance.
        out.writeZero(1 + Long.BYTES);
    }
}
