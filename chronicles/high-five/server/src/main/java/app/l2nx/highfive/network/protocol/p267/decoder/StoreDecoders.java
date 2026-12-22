/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.trade.command.BuyFromStore;
import app.l2nx.highfive.trade.command.SellToStore;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class StoreDecoders {
    private static final int BYTES_PER_PURCHASE = 20;
    private static final int BYTES_PER_SALE = 28;

    private StoreDecoders() {}

    public static Object buy(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPrivateStoreBuy", frame, in -> {
            final int owner = in.readIntLE();
            return new BuyFromStore(owner, rows(in, BYTES_PER_PURCHASE, StoreDecoders::purchase));
        });
    }

    public static Object sell(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPrivateStoreSell", frame, in -> {
            final int owner = in.readIntLE();
            return new SellToStore(owner, rows(in, BYTES_PER_SALE, StoreDecoders::sale));
        });
    }

    private static BuyFromStore.Row purchase(ByteBuf in) {
        final BuyFromStore.Row row = new BuyFromStore.Row(in.readIntLE(), in.readLongLE(), in.readLongLE());
        check(row.itemHandle(), row.count(), row.price());
        return row;
    }

    private static SellToStore.Row sale(ByteBuf in) {
        final int item = in.readIntLE();
        final int template = in.readIntLE();
        in.skipBytes(4); // Unknown.
        final SellToStore.Row row = new SellToStore.Row(item, template, in.readLongLE(), in.readLongLE());
        check(row.itemHandle(), row.count(), row.price());
        return row;
    }

    private static void check(int item, long count, long price) {
        if ((item < 1) || (count < 1) || (price < 0)) {
            throw new PacketDecodeException(count + " of the item " + item + " for " + price);
        }
    }

    private static <T> List<T> rows(ByteBuf in, int bytes, Function<ByteBuf, T> row) {
        final int size = in.readIntLE();
        if ((size <= 0) || (size > PlayerConfig.MAX_ITEM_IN_PACKET) || (((long) size * bytes) != in.readableBytes())) {
            throw new PacketDecodeException("A deal with " + size + " rows");
        }
        final List<T> rows = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            rows.add(row.apply(in));
        }
        return rows;
    }
}
