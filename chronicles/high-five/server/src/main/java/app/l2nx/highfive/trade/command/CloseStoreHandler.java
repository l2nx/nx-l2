/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import org.springframework.stereotype.Component;

@Component
class CloseStoreHandler implements ContextCommandHandler<Player, CloseStore> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player owner, CloseStore command) {
        if (PrivateStores.isOpen(owner)) {
            PrivateStores.close(owner);
            owner.broadcastUserInfo();
        }
    }
}
