/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class OfferItemHandler implements ContextCommandHandler<Player, OfferItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, OfferItem command) {
        Exchanges.offer(player, command.itemHandle(), command.count());
    }
}
