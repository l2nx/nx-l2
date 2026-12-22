/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** What a customer can buy from a store. */
@Builder(toBuilder = true)
public record SPrivateStoreList(int ownerId, boolean soldAsAWhole, long adena, List<StoreItem> items)
        implements WirePacket {
    public SPrivateStoreList {
        items = List.copyOf(items);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xA1);
        out.writeIntLE(ownerId);
        out.writeIntLE(soldAsAWhole ? 1 : 0);
        out.writeLongLE(adena);
        out.writeIntLE(0);
        out.writeIntLE(items.size());
        items.forEach(item -> item.write(out));
    }
}
