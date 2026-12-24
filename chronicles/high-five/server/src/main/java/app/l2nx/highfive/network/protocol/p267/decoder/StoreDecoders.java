/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.DealRows;
import app.l2nx.highfive.trade.command.BuyFromStore;
import app.l2nx.highfive.trade.command.CloseStore;
import app.l2nx.highfive.trade.command.EditBuyList;
import app.l2nx.highfive.trade.command.OpenBuyStore;
import app.l2nx.highfive.trade.command.OpenSellStore;
import app.l2nx.highfive.trade.command.SellToStore;
import app.l2nx.highfive.trade.command.WriteSign;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import org.apache.commons.lang3.StringUtils;

public final class StoreDecoders {
    private static final int BYTES_PER_PURCHASE = 20;
    private static final int BYTES_PER_SALE = 28;
    private static final int BYTES_PER_ITEM_ON_SALE = 20;
    private static final int BYTES_PER_ITEM_ASKED_FOR = 40;
    private static final int LONGEST_TITLE = 29;

    private StoreDecoders() {}

    public static Object buy(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPrivateStoreBuy", frame, in -> {
            final int owner = in.readIntLE();
            return new BuyFromStore(owner, DealRows.read(in, 1, BYTES_PER_PURCHASE, StoreDecoders::purchase));
        });
    }

    public static Object sell(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPrivateStoreSell", frame, in -> {
            final int owner = in.readIntLE();
            return new SellToStore(owner, DealRows.read(in, 1, BYTES_PER_SALE, StoreDecoders::sale));
        });
    }

    public static Object openSelling(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("SetPrivateStoreListSell", frame, in -> {
            final boolean soldAsAWhole = in.readIntLE() == 1;
            return new OpenSellStore(soldAsAWhole, DealRows.read(in, 0, BYTES_PER_ITEM_ON_SALE, StoreDecoders::onSale));
        });
    }

    public static Object openBuying(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "SetPrivateStoreListBuy",
                frame,
                in -> new OpenBuyStore(DealRows.read(in, 0, BYTES_PER_ITEM_ASKED_FOR, StoreDecoders::askedFor)));
    }

    public static Object editBuyList(ByteBuf frame, GameConnection connection) {
        return new EditBuyList();
    }

    public static Object close(ByteBuf frame, GameConnection connection) {
        return new CloseStore();
    }

    public static Object signOfSelling(ByteBuf frame, GameConnection connection) {
        return sign(PrivateStoreType.SELL, frame);
    }

    public static Object signOfPackage(ByteBuf frame, GameConnection connection) {
        return sign(PrivateStoreType.PACKAGE_SELL, frame);
    }

    public static Object signOfBuying(ByteBuf frame, GameConnection connection) {
        return sign(PrivateStoreType.BUY, frame);
    }

    private static WriteSign sign(PrivateStoreType kind, ByteBuf frame) {
        final String title = Wire.readString(frame);
        if (title.length() > LONGEST_TITLE) {
            throw new PacketDecodeException("A title of " + title.length() + " characters");
        }
        return new WriteSign(kind, StringUtils.defaultIfBlank(title, null));
    }

    private static OpenSellStore.Row onSale(ByteBuf in) {
        final OpenSellStore.Row row = new OpenSellStore.Row(in.readIntLE(), in.readLongLE(), in.readLongLE());
        check(row.itemHandle(), row.count(), row.price());
        return row;
    }

    private static OpenBuyStore.Row askedFor(ByteBuf in) {
        final int template = in.readIntLE();
        in.skipBytes(4); // Unknown.
        final OpenBuyStore.Row row = new OpenBuyStore.Row(template, in.readLongLE(), in.readLongLE());
        in.skipBytes(16); // Unknown.
        check(row.itemTemplateId(), row.count(), row.price());
        return row;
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
}
