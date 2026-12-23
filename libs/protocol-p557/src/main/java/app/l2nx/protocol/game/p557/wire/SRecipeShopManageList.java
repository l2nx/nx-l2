/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * The layout is that of a reference server, no client has confirmed it. High Five has the owner first and the kind third.
 */
@Builder(toBuilder = true)
public record SRecipeShopManageList(int ownerId, int kind, int adena, List<Integer> recipeIds, List<Offer> offers)
        implements WirePacket {
    public SRecipeShopManageList {
        recipeIds = List.copyOf(recipeIds);
        offers = List.copyOf(offers);
    }

    public record Offer(int recipeId, long price) {
        static void write(ByteBuf out, List<Offer> offers) {
            out.writeIntLE(offers.size());
            for (Offer offer : offers) {
                out.writeIntLE(offer.recipeId());
                // Of unknown meaning.
                out.writeIntLE(0);
                out.writeLongLE(offer.price());
            }
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xDE);
        out.writeIntLE(kind);
        out.writeIntLE(adena);
        out.writeIntLE(ownerId);
        SRecipeBookItemList.writeNumbered(out, recipeIds);
        Offer.write(out, offers);
    }
}
