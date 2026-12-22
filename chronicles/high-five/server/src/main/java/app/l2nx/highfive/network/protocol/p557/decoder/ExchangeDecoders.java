/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.exchange.command.AnswerExchange;
import app.l2nx.highfive.exchange.command.AskForExchange;
import app.l2nx.highfive.exchange.command.ConfirmExchange;
import app.l2nx.highfive.exchange.command.OfferItem;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.wire.CTradeAdd;
import app.l2nx.protocol.game.p557.wire.CTradeDone;
import app.l2nx.protocol.game.p557.wire.CTradeRequest;
import app.l2nx.protocol.game.p557.wire.CTradeStart;
import io.netty.buffer.ByteBuf;

public final class ExchangeDecoders {
    private ExchangeDecoders() {}

    public static Object request(ByteBuf frame, GameConnection connection) {
        return new AskForExchange(CTradeRequest.decode(frame).objectId());
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return new AnswerExchange(CTradeStart.decode(frame).accepted());
    }

    public static Object addItem(ByteBuf frame, GameConnection connection) {
        final CTradeAdd packet = CTradeAdd.decode(frame);
        return new OfferItem(packet.objectId(), packet.count());
    }

    public static Object done(ByteBuf frame, GameConnection connection) {
        return new ConfirmExchange(CTradeDone.decode(frame).confirmed());
    }
}
