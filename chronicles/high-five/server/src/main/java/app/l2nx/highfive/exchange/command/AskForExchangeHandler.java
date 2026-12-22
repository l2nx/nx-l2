/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.exchange.ExchangeRefusals;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class AskForExchangeHandler implements ContextCommandHandler<Player, AskForExchange> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AskForExchange command) {
        final Player partner = World.getPlayer(command.partnerHandle());
        final ViewEvent refusal =
                partner == null ? MessageShown.of(MessageKey.INVALID_TARGET) : refusalOf(player, partner);
        if (refusal != null) {
            player.getPort().emit(refusal);
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }
        player.onTransactionRequest(partner, RequestKind.EXCHANGE);
        partner.getPort().emit(new ExchangeAsked(player.getObjectId(), player.getLevel()));
        player.getPort().emit(ExchangeRefusals.about(MessageKey.YOU_HAVE_REQUESTED_A_TRADE_WITH_C1, partner));
    }

    private static ViewEvent refusalOf(Player player, Player partner) {
        final ViewEvent refusal = ExchangeRefusals.of(player, partner);
        if (refusal != null) {
            return refusal;
        }
        if (player.isProcessingRequest()) {
            return MessageShown.of(MessageKey.YOU_ARE_ALREADY_TRADING_WITH_SOMEONE);
        }
        if (partner.isProcessingRequest()) {
            return ExchangeRefusals.about(
                    MessageKey.C1_IS_ALREADY_TRADING_WITH_ANOTHER_PERSON_PLEASE_TRY_AGAIN_LATER, partner);
        }
        if (BlockList.isBlocked(partner, player)) {
            return MessageShown.of(
                    MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST, new MessageParam.Text(partner.getName()));
        }
        if (Exchanges.isRefusing(partner)) {
            return ServerTextShown.of(ServerText.TRADE_PARTNER_REFUSES_TRADES);
        }
        // Last: it counts the questions that are really asked.
        return player.getClient().getFloodProtectors().admits(PacketLimit.QUESTION)
                ? null
                : ServerTextShown.of(ServerText.TRADING_TOO_FAST);
    }
}
