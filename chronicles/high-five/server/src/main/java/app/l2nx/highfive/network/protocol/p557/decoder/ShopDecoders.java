/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.shop.command.BuyFromShop;
import app.l2nx.highfive.shop.command.ExchangeByList;
import app.l2nx.highfive.shop.command.SellToShop;
import app.l2nx.highfive.shop.command.TakeRefund;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p557.clientpackets.CMultiSellChoose;
import app.l2nx.protocol.game.p557.wire.CBuyList;
import app.l2nx.protocol.game.p557.wire.CExRefundReq;
import app.l2nx.protocol.game.p557.wire.CSellList;
import io.netty.buffer.ByteBuf;
import java.util.List;

public final class ShopDecoders {
    private ShopDecoders() {}

    public static Object buy(ByteBuf frame, GameConnection connection) {
        final CBuyList packet = CBuyList.decode(frame);
        return new BuyFromShop(
                packet.listId(),
                checked(packet.rows()).stream()
                        .map(row -> {
                            check(row.itemId(), row.count());
                            return new BuyFromShop.Line(row.itemId(), row.count());
                        })
                        .toList());
    }

    public static Object sell(ByteBuf frame, GameConnection connection) {
        final CSellList packet = CSellList.decode(frame);
        return new SellToShop(
                packet.listId(),
                checked(packet.rows()).stream()
                        .map(row -> {
                            check(row.objectId(), row.count());
                            return new SellToShop.Line(row.objectId(), row.count());
                        })
                        .toList());
    }

    public static Object refund(ByteBuf frame, GameConnection connection) {
        final CExRefundReq packet = CExRefundReq.decode(frame);
        return new TakeRefund(packet.listId(), checked(packet.positions()));
    }

    public static Object exchange(ByteBuf frame, GameConnection connection) {
        final CMultiSellChoose packet = CMultiSellChoose.decode(frame);
        check(packet.entryId(), packet.amount());
        return ExchangeByList.builder()
                .listId(packet.listId())
                .entryId(packet.entryId())
                .amount(packet.amount())
                .build();
    }

    private static <T> List<T> checked(List<T> rows) {
        if (rows.isEmpty()
                || (rows.size() > GameSettings.INVENTORY.get().slots().most())) {
            throw new PacketDecodeException("A shop deal with " + rows.size() + " rows");
        }
        return rows;
    }

    private static void check(int item, long count) {
        if ((item < 1) || (count < 1)) {
            throw new PacketDecodeException(count + " of the item " + item);
        }
    }
}
