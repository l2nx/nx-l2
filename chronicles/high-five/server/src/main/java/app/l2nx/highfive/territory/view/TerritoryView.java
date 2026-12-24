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
package app.l2nx.highfive.territory.view;

import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import java.util.List;
import lombok.Builder;

/**
 * @param castle the name of its castle
 * @param owner the clan that holds it
 * @param wards the ids of the territories whose wards stand here
 */
@Builder(toBuilder = true)
public record TerritoryView(int id, String castle, String owner, List<Integer> wards) {
    /** The territory of a castle has the id of the castle after this one. */
    public static final int FIRST_ID = 80;

    /** Those that belong to a clan. */
    static List<TerritoryView> all() {
        return TerritoryWarManager.getInstance().getAllTerritories().stream()
                .map(territory -> TerritoryView.builder()
                        .id(territory.getTerritoryId())
                        .castle(CastleManager.getInstance()
                                .getCastleById(territory.getCastleId())
                                .getName())
                        .owner(territory.getOwnerClan().getName())
                        .wards(List.copyOf(territory.getOwnedWardIds()))
                        .build())
                .toList();
    }
}
