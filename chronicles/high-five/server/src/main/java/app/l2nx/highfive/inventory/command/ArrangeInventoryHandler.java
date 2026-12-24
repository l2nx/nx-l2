/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.inventory.command.ArrangeInventory.Place;
import app.l2nx.highfive.item.PlayerInventory;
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
