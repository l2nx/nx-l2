/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
