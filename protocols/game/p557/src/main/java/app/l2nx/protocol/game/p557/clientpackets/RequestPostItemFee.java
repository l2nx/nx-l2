/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

public record RequestPostItemFee(List<Item> items) implements GameClientPacket {
    private static final int ITEM_BYTES = Integer.BYTES + Long.BYTES;

    public RequestPostItemFee {
        items = List.copyOf(Objects.requireNonNull(items, "items"));
    }

    @Builder(toBuilder = true)
    public record Item(int unknown1, long itemCount) {}

    public static RequestPostItemFee decode(ByteBuf body) {
        return Bodies.parse("RequestPostItemFee", body, in -> {
            final int count = Bodies.count(in.readIntLE(), in, ITEM_BYTES);
            final List<Item> items = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                items.add(new Item(in.readIntLE(), in.readLongLE()));
            }
            return new RequestPostItemFee(items);
        });
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_POST_ITEM_FEE.write(out);
        out.writeIntLE(items.size());
        for (Item item : items) {
            out.writeIntLE(item.unknown1());
            out.writeLongLE(item.itemCount());
        }
    }
}
