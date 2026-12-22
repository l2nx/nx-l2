/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.exchange.command.AnswerExchange;
import app.l2nx.highfive.exchange.command.AskForExchange;
import app.l2nx.highfive.exchange.command.ConfirmExchange;
import app.l2nx.highfive.exchange.command.OfferItem;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class ExchangeDecoders {
    private static final int YES = 1;

    private ExchangeDecoders() {}

    public static Object request(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("TradeRequest", frame, in -> new AskForExchange(in.readIntLE()));
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("AnswerTradeRequest", frame, in -> new AnswerExchange(in.readIntLE() == YES));
    }

    public static Object addItem(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("AddTradeItem", frame, in -> {
            // The number of the exchange, which the client makes up: a player has only one.
            in.readIntLE();
            return new OfferItem(in.readIntLE(), in.readLongLE());
        });
    }

    public static Object done(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("TradeDone", frame, in -> new ConfirmExchange(in.readIntLE() == YES));
    }
}
