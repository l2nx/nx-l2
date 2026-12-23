/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.inventory.command.ArrangeInventory.Place;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ArrangeInventoryHandler implements ContextCommandHandler<Player, ArrangeInventory> {
    /** A client is told a slot in one byte, whose last value means none. */
    private static final int SLOTS = 255;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ArrangeInventory command) {
        final PlayerInventory inventory = player.getInventory();
        // Nobody has more places than items.
        final int count = Math.min(command.places().size(), inventory.getSize());
        for (Place place : command.places().subList(0, count)) {
            if ((place.slot() < 0) || (place.slot() >= SLOTS)) {
                continue;
            }
            final Item item = inventory.getItemByObjectId(place.itemHandle());
            // The slot of a worn item is where it is worn.
            if ((item != null) && (item.getItemLocation() == ItemLocation.INVENTORY)) {
                inventory.arrange(item, place.slot());
            }
        }
    }
}
