/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.warehouse;

import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;

import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** The windows of a warehouse that list one kind of items in a chosen order, money first. */
public final class SortedWarehouses {
    private static final Comparator<Item> MONEY_FIRST = comparing(item -> !isMoney(item));
    private static final Comparator<Item> BY_NAME = MONEY_FIRST.thenComparing(Item::getName);
    private static final Set<EtcItemType> LISTED_APART =
            Set.of(EtcItemType.MATERIAL, EtcItemType.RECIPE, EtcItemType.SCROLL, EtcItemType.SHOT);

    private SortedWarehouses() {}

    /** @param link the player pressed: after the first word the kind of the items, then the order; both may be missing */
    public static void show(Player player, WarehouseKind kind, String link) {
        final String[] words = link.split(" ");
        final Predicate<Item> chosen = filterOf(words.length < 2 ? "ALL" : words[1]);
        final Comparator<Item> order = orderOf(words.length < 3 ? "A2Z" : words[2]);
        Warehouses.showWithdrawal(
                player,
                kind,
                items ->
                        items.filter(item -> isMoney(item) || chosen.test(item)).sorted(order));
    }

    private static Comparator<Item> orderOf(String word) {
        return switch (word) {
            case "Z2A" -> BY_NAME.reversed();
            case "GRADE" -> then(comparing(item -> item.getTemplate().getCrystalType()));
            case "TYPE" -> then(comparing(item -> item.getTemplate().getMaterialType()));
            case "LEVEL" -> then(comparing(SortedWarehouses::recipeLevel, nullsLast(naturalOrder())));
            default -> BY_NAME;
        };
    }

    private static Comparator<Item> then(Comparator<Item> order) {
        return MONEY_FIRST.thenComparing(order).thenComparing(Item::getName);
    }

    /** @return {@code null} for what is no known recipe */
    private static Integer recipeLevel(Item item) {
        final RecipeList recipe = RecipeData.getInstance().getRecipeByItemId(item.getId());
        return recipe == null ? null : recipe.getLevel();
    }

    private static Predicate<Item> filterOf(String word) {
        return switch (word) {
            case "WEAPON" -> item -> item.isWeapon() || (item.getItemType() == EtcItemType.ARROW);
            case "ARMOR" -> Item::isArmor;
            case "MATERIAL" -> item -> item.getItemType() == EtcItemType.MATERIAL;
            case "RECIPE" -> item -> item.getItemType() == EtcItemType.RECIPE;
            case "AMULETT" -> item -> item.isEtcItem() && isAmulet(item);
            case "SPELLBOOK" -> {
                final IntSet bookIds = SkillTreeData.getInstance().getClassSkillItemIds();
                yield item -> item.isEtcItem() && bookIds.contains(item.getId()) && !isAmulet(item);
            }
            case "CONSUMABLE" ->
                item -> (item.getItemType() == EtcItemType.SCROLL) || (item.getItemType() == EtcItemType.SHOT);
            case "OTHER" -> item -> item.isEtcItem() && !LISTED_APART.contains(item.getItemType());
            default -> _ -> true;
        };
    }

    private static boolean isAmulet(Item item) {
        return item.getName().toUpperCase(Locale.ROOT).startsWith("AMULET");
    }

    private static boolean isMoney(Item item) {
        return item.getTemplate().getType2() == ItemTemplate.TYPE2_MONEY;
    }
}
