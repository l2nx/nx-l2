/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.territory.model;

import java.util.List;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The wards a territory owns, and what has happened to it in the last war. A territory without a row owns only its own ward.
 *
 * @param fallenNpcs the places of its NPCs in the list of the territory, wards not counted, from 0
 */
@Table("territory_states")
@Builder(toBuilder = true)
public record TerritoryState(
        @Id int territoryId,
        List<Integer> ownedWardTerritoryIds,
        int npcKillCount,
        int capturedWardCount,
        boolean catapultDestroyed,
        List<Integer> fallenNpcs) {
    public TerritoryState {
        ownedWardTerritoryIds = List.copyOf(ownedWardTerritoryIds);
        fallenNpcs = List.copyOf(fallenNpcs);
    }
}
