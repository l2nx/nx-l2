/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.StoreList;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.view.StoreSignShown;
import org.springframework.stereotype.Component;

@Component
class WriteSignHandler implements ContextCommandHandler<Player, WriteSign> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player owner, WriteSign command) {
        final StoreList list =
                command.kind() == PrivateStoreType.BUY ? StoreLists.buyListOf(owner) : StoreLists.sellListOf(owner);
        list.setTitle(command.title());
        // The others see it when the store opens.
        owner.tell(new StoreSignShown(owner.getObjectId(), command.kind(), command.title()));
    }
}
