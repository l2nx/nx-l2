/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.LocationUtil;

/**
 * One piece made from a recipe. Each method says whether the piece was tried, be it that it failed; for a refusal, which
 * takes nothing and which the player is told, it is {@code false}.
 */
public final class Crafts {
    private static final int WORKSHOP_REACH = 150;

    private Crafts() {}

    /** The player crafts for itself. */
    public static boolean craft(Player player, int recipeId) {
        if (isTrading(player)) {
            return false;
        }
        if ((player.isInCombat() && !PlayerConfig.CRAFTING_IN_COMBAT) || Duels.isInDuel(player)) {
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
        return (PrivateStores.kindOf(master) == PrivateStoreType.MANUFACTURE)
                && ((master.getInstanceId() == customer.getInstanceId()) || (customer.getInstanceId() == -1))
                && LocationUtil.checkIfInRange(WORKSHOP_REACH, customer, master, true)
                && seen.equals(Workshops.offerOf(master, seen.recipeId()))
                && RecipeBooks.holds(master, seen.recipeId());
    }
}
