/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ConfirmExchangeHandler implements ContextCommandHandler<Player, ConfirmExchange> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ConfirmExchange command) {
        if (!command.confirmed()) {
            Exchanges.cancel(player);
        } else if (player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            Exchanges.confirm(player);
        } else {
            player.tell(ServerText.TRADING_TOO_FAST);
        }
    }
}
