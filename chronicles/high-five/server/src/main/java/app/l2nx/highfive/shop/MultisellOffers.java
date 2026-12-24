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
package app.l2nx.highfive.shop;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.mechanics.multisell.Entry;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;

/** Makes the lines a player is shown from a list of the datapack. */
final class MultisellOffers {
    /** The number of a line is that of the entry with the enchant level of the shown item, as clients have always got it. */
    private static final int ENTRY_ID_STEP = 100_000;

    private MultisellOffers() {}

    static List<MultisellOffer> all(ListContainer list, double taxRate) {
        return list.getEntries().stream()
                .map(entry -> offer(entry, null, taxRate))
                .toList();
    }

    /** Of each entry whose first ingredient the player holds and does not wear, for the first such item of the bag. */
    static List<MultisellOffer> forItemsOf(Player player, ListContainer list, double taxRate) {
        // The longest list has thousands of entries: the bag is walked once, not for each of them.
        final Int2ObjectMap<ItemView> held = new Int2ObjectOpenHashMap<>();
        for (Item item : player.getInventory().getItems()) {
            if (!item.isEquipped() && !isMoney(item) && !held.containsKey(item.getId())) {
                held.put(item.getId(), ItemViews.of(item));
            }
        }
        final List<MultisellOffer> offers = new ArrayList<>();
        for (Entry entry : list.getEntries()) {
            final ItemView item = entry.getIngredients().isEmpty()
                    ? null
                    : held.get(entry.getIngredients().getFirst().getItemId());
            if (item != null) {
                offers.add(offer(entry, list.getMaintainEnchantment() ? item : null, taxRate));
            }
        }
        return offers;
    }

    private static boolean isMoney(Item item) {
        return (item.getId() == Inventory.ADENA_ID) || (item.getId() == Inventory.ANCIENT_ADENA_ID);
    }

    /** @param like the item whose enchant, augmentation and attributes go over to the product, {@code null} for none */
    private static MultisellOffer offer(Entry entry, ItemView like, double taxRate) {
        final List<MultisellGood> price = new ArrayList<>(entry.getIngredients().size());
        long adena = 0;
        long tax = 0;
        for (Ingredient ingredient : entry.getIngredients()) {
            if (ingredient.getItemId() != Inventory.ADENA_ID) {
                price.add(good(ingredient, isShown(ingredient, like) ? like : null));
            } else if (ingredient.isTaxIngredient()) {
                tax += Math.round(ingredient.getItemCount() * taxRate);
            } else {
                adena += ingredient.getItemCount();
            }
        }
        if ((adena + tax) > 0) {
            price.add(MultisellGood.builder()
                    .itemTemplateId(Inventory.ADENA_ID)
                    .count(adena + tax)
                    .build());
        }

        return MultisellOffer.builder()
                .entryId((entry.getEntryId() * ENTRY_ID_STEP) + (like == null ? 0 : like.enchantLevel()))
                .stackable(entry.getProducts().stream().allMatch(Ingredient::isStackable))
                .price(price)
                .products(entry.getProducts().stream()
                        .map(product -> (like != null) && product.isArmorOrWeapon()
                                ? good(product, like)
                                : withDefaultEnchant(product))
                        .toList())
                .tax(tax)
                .build();
    }

    private static boolean isShown(Ingredient ingredient, ItemView like) {
        return (like != null) && (ingredient.getItemId() == like.itemTemplateId());
    }

    private static MultisellGood good(Ingredient of, ItemView like) {
        final Points points = Points.of(of.getItemId());
        return MultisellGood.builder()
                .itemTemplateId(points == null ? of.getItemId() : 0)
                .points(points)
                .count(of.getItemCount())
                .enchantLevel(like == null ? of.getEnchantLevel() : like.enchantLevel())
                .kept(of.getMaintainIngredient())
                .like(like)
                .build();
    }

    private static MultisellGood withDefaultEnchant(Ingredient product) {
        final MultisellGood good = good(product, null);
        final int enchant = product.isArmorOrWeapon() ? product.getTemplate().getDefaultEnchantLevel() : 0;
        return enchant > 0 ? good.toBuilder().enchantLevel(enchant).build() : good;
    }
}
