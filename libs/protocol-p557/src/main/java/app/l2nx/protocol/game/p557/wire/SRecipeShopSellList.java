/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The layout is that of a reference server, no client has confirmed it. */
@Builder(toBuilder = true)
public record SRecipeShopSellList(int masterId, int mp, int maxMp, long adena, List<SRecipeShopManageList.Offer> offers)
        implements WirePacket {
    public SRecipeShopSellList {
        offers = List.copyOf(offers);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xDF);
        out.writeIntLE(masterId);
        out.writeIntLE(mp);
        out.writeIntLE(maxMp);
        out.writeLongLE(adena);
        SRecipeShopManageList.Offer.write(out, offers);
    }
}
