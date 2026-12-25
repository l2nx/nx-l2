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
package app.l2nx.highfive.inventory.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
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
                .clanWarehouse(GameSettings.WAREHOUSE.get().slots().clan())
                .sellStore(player.getPrivateSellStoreLimit())
                .buyStore(player.getPrivateBuyStoreLimit())
                .dwarvenRecipes(RecipeBooks.dwarvenLimitOf(player))
                .commonRecipes(RecipeBooks.commonLimitOf(player))
                .bagFromSkills((int) player.calcStat(Stat.INV_LIM, 0, null, null))
                .questItems(GameSettings.INVENTORY.get().slots().questItems())
                .build();
    }
}
