/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.inventory.view.LinkedItemShown;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

/** Only of an item its owner has linked: the handles of all others tell nothing. */
@Component
class ShowLinkedItemHandler implements ContextCommandHandler<Player, ShowLinkedItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowLinkedItem command) {
        final Item item = LiveItems.find(command.itemHandle());
        if ((item != null) && item.isPublished()) {
            player.tell(new LinkedItemShown(ItemViews.of(item)));
        }
    }
}
