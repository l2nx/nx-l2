/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.itemauction.command.BidInItemAuction;
import app.l2nx.highfive.itemauction.command.ShowItemAuction;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.shop.command.BuyMallProduct;
import app.l2nx.highfive.shop.command.ShowGamePoints;
import app.l2nx.highfive.shop.command.ShowMallProduct;
import app.l2nx.highfive.shop.command.ShowMallProducts;
import app.l2nx.highfive.shop.command.ShowRecentMallProducts;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** The item mall and the auction of items. */
public final class MallDecoders {
    private MallDecoders() {}

    public static Object bid(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestBidItemAuction", frame, in -> new BidInItemAuction(in.readIntLE(), in.readLongLE()));
    }

    public static Object auction(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestInfoItemAuction", frame, in -> new ShowItemAuction(in.readIntLE()));
    }

    public static Object points(ByteBuf frame, GameConnection connection) {
        return ShowGamePoints.INSTANCE;
    }

    public static Object products(ByteBuf frame, GameConnection connection) {
        return ShowMallProducts.INSTANCE;
    }

    public static Object product(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestBrProductInfo", frame, in -> new ShowMallProduct(in.readIntLE()));
    }

    public static Object buy(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestBrBuyProduct", frame, in -> new BuyMallProduct(in.readIntLE(), in.readIntLE()));
    }

    public static Object recent(ByteBuf frame, GameConnection connection) {
        return ShowRecentMallProducts.INSTANCE;
    }
}
