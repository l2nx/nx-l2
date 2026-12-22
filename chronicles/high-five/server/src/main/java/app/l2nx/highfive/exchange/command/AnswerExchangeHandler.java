/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.exchange.ExchangeRefusals;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class AnswerExchangeHandler implements ContextCommandHandler<Player, AnswerExchange> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AnswerExchange command) {
        // Null when the one who asked has left the game or the request has expired.
        final Player asking = player.getActiveRequester(RequestKind.EXCHANGE);
        if (asking == null) {
            player.getPort().emit(new ExchangeClosed(false));
            player.getPort().emit(MessageShown.of(MessageKey.PLAYER_NOT_ONLINE));
            return;
        }
        player.setActiveRequester(null);
        asking.onTransactionResponse();

        final ViewEvent refusal = command.accepted() ? ExchangeRefusals.of(player, asking) : null;
        if (command.accepted() && (refusal == null)) {
            Exchanges.open(asking, player);
            return;
        }
        asking.getPort().emit(ExchangeRefusals.about(MessageKey.C1_HAS_DENIED_YOUR_REQUEST_TO_TRADE, player));
        if (refusal != null) {
            player.getPort().emit(refusal);
        }
    }
}
