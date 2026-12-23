/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The layout is that of a reference server, no client has confirmed it. */
@Builder(toBuilder = true)
public record SRecipeShopItemInfo(int masterId, int recipeId, int mp, int maxMp, long price) implements WirePacket {
    private static final int NOT_TRIED = -1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xE0);
        out.writeIntLE(masterId);
        out.writeIntLE(recipeId);
        out.writeIntLE(mp);
        out.writeIntLE(maxMp);
        out.writeIntLE(NOT_TRIED);
        out.writeLongLE(price);
        // No offering for a better chance.
        out.writeZero(1 + Long.BYTES);
    }
}
