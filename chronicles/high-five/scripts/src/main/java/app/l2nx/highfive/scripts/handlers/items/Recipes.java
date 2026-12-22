/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.handlers.items;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.recipe.RecipeBooks;

/**
 * @author Zoey76
 */
public class Recipes implements IItemHandler {
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer()) {
            playable.tell(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return false;
        }

        if (!PlayerConfig.IS_CRAFTING_ENABLED) {
            playable.sendMessage("Crafting is disabled, you cannot register this recipe.");
            return false;
        }

        final Player player = playable.asPlayer();
        if (player.isCrafting()) {
            player.tell(MessageKey.YOU_MAY_NOT_ALTER_YOUR_RECIPE_BOOK_WHILE_ENGAGED_IN_MANUFACTURING);
            return false;
        }

        final RecipeList rp = RecipeData.getInstance().getRecipeByItemId(item.getId());
        if (rp == null) {
            return false;
        }

        if (RecipeBooks.holds(player, rp.getId())) {
            player.tell(MessageKey.THAT_RECIPE_IS_ALREADY_REGISTERED);
            return false;
        }

        final boolean dwarven = rp.isDwarvenRecipe();
        final int craftLevel =
                dwarven ? RecipeBooks.dwarvenCraftLevelOf(player) : RecipeBooks.commonCraftLevelOf(player);
        if (craftLevel == 0) {
            player.tell(MessageKey.THE_RECIPE_CANNOT_BE_REGISTERED_YOU_DO_NOT_HAVE_THE_ABILITY_TO_CREATE_ITEMS);
            return false;
        }

        if (rp.getLevel() > craftLevel) {
            player.tell(MessageKey.YOUR_CREATE_ITEM_LEVEL_IS_TOO_LOW_TO_REGISTER_THIS_RECIPE);
            return false;
        }

        final int limit = dwarven ? RecipeBooks.dwarvenLimitOf(player) : RecipeBooks.commonLimitOf(player);
        final int known = (dwarven ? RecipeBooks.dwarvenOf(player) : RecipeBooks.commonOf(player)).size();
        if (known >= limit) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.UP_TO_S1_RECIPES_CAN_BE_REGISTERED);
            sm.number(limit);
            player.tell(sm.build());
            return false;
        }

        RecipeBooks.learn(player, rp);

        player.destroyItem(ItemProcessType.NONE, item.getObjectId(), 1, null, false);
        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_HAS_BEEN_ADDED);
        sm.item(item.getId());
        player.tell(sm.build());
        return true;
    }
}
