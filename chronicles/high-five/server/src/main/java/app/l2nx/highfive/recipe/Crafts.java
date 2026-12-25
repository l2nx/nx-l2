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
package app.l2nx.highfive.recipe;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.trade.PrivateStores;

/**
 * One piece made from a recipe. Each method says whether the piece was tried, be it that it failed; for a refusal, which
 * takes nothing and which the player is told, it is {@code false}.
 */
public final class Crafts {

    private Crafts() {}

    /** The player crafts for itself. */
    public static boolean craft(Player player, int recipeId) {
        if (isTrading(player)) {
            return false;
        }
        if ((player.isInCombat() && !GameSettings.CRAFTING.get().inCombat()) || Duels.isInDuel(player)) {
            player.tell(
                    MessageKey.WHILE_YOU_ARE_ENGAGED_IN_COMBAT_YOU_CANNOT_OPERATE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            return false;
        }
        final RecipeList recipe = RecipeData.getInstance().getRecipeList(recipeId);
        if ((recipe == null) || !RecipeBooks.holds(player, recipeId)) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return new Craft(recipe, player).make();
    }

    /** @param seen by the customer, who pays that price or nothing: the owner may have changed the workshop since */
    public static boolean craftFor(Player customer, Player master, WorkshopOffer seen) {
        if (isTrading(customer)) {
            return false;
        }
        final RecipeList recipe = RecipeData.getInstance().getRecipeList(seen.recipeId());
        if ((recipe == null) || !isOffered(customer, master, seen)) {
            customer.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return new Craft(recipe, master, customer, seen).make();
    }

    private static boolean isTrading(Player player) {
        if (PrivateStores.isOpen(player)) {
            player.tell(ServerText.CANNOT_CRAFT_WHILE_TRADING);
            return true;
        }
        return false;
    }

    private static boolean isOffered(Player customer, Player master, WorkshopOffer seen) {
        return Workshops.isOpenFor(customer, master)
                && seen.equals(Workshops.offerOf(master, seen.recipeId()))
                && RecipeBooks.holds(master, seen.recipeId());
    }
}
