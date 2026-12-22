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
import app.l2nx.highfive.exchange.ExchangeRefusals;
import app.l2nx.highfive.exchange.ExchangeRequest;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.request.PlayerRequests;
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
                partner == null ? MessageShown.of(MessageKey.INVALID_TARGET) : ExchangeRefusals.of(player, partner);
        if (refusal != null) {
            player.tell(refusal);
        } else if (PlayerRequests.mayAsk(player, partner)) {
            if (Exchanges.isRefusing(partner)) {
                player.tell(ServerText.TRADE_PARTNER_REFUSES_TRADES);
            } else if (!player.getClient().getFloodProtectors().admits(PacketLimit.QUESTION)) {
                // Last: it counts the questions that are really asked.
                player.tell(ServerText.TRADING_TOO_FAST);
            } else {
                PlayerRequests.ask(player, partner, new ExchangeRequest());
                partner.tell(new ExchangeAsked(player.getObjectId(), player.getLevel()));
                player.tell(ExchangeRefusals.about(MessageKey.YOU_HAVE_REQUESTED_A_TRADE_WITH_C1, partner));
                return;
            }
        }
        player.tell(ActionCancelled.INSTANCE);
    }
}
