/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.DealRows;
import app.l2nx.highfive.shop.command.BuyFromShop;
import app.l2nx.highfive.shop.command.ExchangeByList;
import app.l2nx.highfive.shop.command.SellToShop;
import app.l2nx.highfive.shop.command.TakeRefund;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;

public final class ShopDecoders {
    private static final int BYTES_PER_PURCHASE = 12;
    private static final int BYTES_PER_SALE = 16;
    private static final int BYTES_PER_REFUND = 4;
    /** Enchant, augmentation and attributes of the line, which the server knows. */
    private static final int BYTES_OF_THE_SHOWN_ENCHANT = 26;

    private ShopDecoders() {}

    public static Object buy(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestBuyItem",
                frame,
                in -> new BuyFromShop(
                        in.readIntLE(), DealRows.read(in, 1, BYTES_PER_PURCHASE, ShopDecoders::purchase)));
    }

    public static Object sell(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestSellItem",
                frame,
                in -> new SellToShop(in.readIntLE(), DealRows.read(in, 1, BYTES_PER_SALE, ShopDecoders::sale)));
    }

    public static Object refund(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestRefundItem",
                frame,
                in -> new TakeRefund(in.readIntLE(), DealRows.read(in, 1, BYTES_PER_REFUND, ByteBuf::readIntLE)));
    }

    public static Object exchange(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("MultiSellChoose", frame, in -> {
            final ExchangeByList command = ExchangeByList.builder()
                    .listId(in.readIntLE())
                    .entryId(in.readIntLE())
                    .amount(in.readLongLE())
                    .build();
            in.skipBytes(BYTES_OF_THE_SHOWN_ENCHANT);
            check(command.entryId(), command.amount());
            return command;
        });
    }

    private static BuyFromShop.Line purchase(ByteBuf in) {
        final BuyFromShop.Line line = new BuyFromShop.Line(in.readIntLE(), in.readLongLE());
        check(line.itemTemplateId(), line.count());
        return line;
    }

    private static SellToShop.Line sale(ByteBuf in) {
        final int item = in.readIntLE();
        in.skipBytes(4); // The template, which the server knows.
        final SellToShop.Line line = new SellToShop.Line(item, in.readLongLE());
        check(line.itemHandle(), line.count());
        return line;
    }

    private static void check(int item, long count) {
        if ((item < 1) || (count < 1)) {
            throw new PacketDecodeException(count + " of the item " + item);
        }
    }
}
