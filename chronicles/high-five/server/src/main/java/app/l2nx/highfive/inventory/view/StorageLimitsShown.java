/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.recipe.RecipeBooks;
import lombok.Builder;

/**
 * How much the player may hold.
 *
 * @param bagFromSkills part of the bag that comes from skills
 */
@Builder(toBuilder = true)
public record StorageLimitsShown(
        int bag,
        int warehouse,
        int clanWarehouse,
        int sellStore,
        int buyStore,
        int dwarvenRecipes,
        int commonRecipes,
        int bagFromSkills,
        int questItems)
        implements ViewEvent {
    public static StorageLimitsShown of(Player player) {
        return StorageLimitsShown.builder()
                .bag(player.getInventoryLimit())
                .warehouse(player.getWareHouseLimit())
                .clanWarehouse(PlayerConfig.WAREHOUSE_SLOTS_CLAN)
                .sellStore(player.getPrivateSellStoreLimit())
                .buyStore(player.getPrivateBuyStoreLimit())
                .dwarvenRecipes(RecipeBooks.dwarvenLimitOf(player))
                .commonRecipes(RecipeBooks.commonLimitOf(player))
                .bagFromSkills((int) player.calcStat(Stat.INV_LIM, 0, null, null))
                .questItems(PlayerConfig.INVENTORY_MAXIMUM_QUEST_ITEMS)
                .build();
    }
}
