/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemViews;
import java.util.List;

/** The inventory of a player or a pet a game master looks at. */
public record InventoryInspected(String ownerName, int limit, List<ItemView> items) implements ViewEvent {
    public InventoryInspected {
        items = List.copyOf(items);
    }

    public static InventoryInspected of(Player player) {
        return new InventoryInspected(player.getName(), player.getInventoryLimit(), views(player.getInventory()));
    }

    public static InventoryInspected of(Pet pet) {
        return new InventoryInspected(pet.getName(), pet.getInventoryLimit(), views(pet.getInventory()));
    }

    private static List<ItemView> views(ItemContainer inventory) {
        return inventory.getItems().stream().map(ItemViews::of).toList();
    }
}
