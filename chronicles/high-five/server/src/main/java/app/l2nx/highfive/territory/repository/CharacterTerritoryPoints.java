/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.repository;

import app.l2nx.highfive.territory.model.WarDeeds;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_territory_points")
@Builder(toBuilder = true)
public record CharacterTerritoryPoints(
        @Id UUID characterId,
        Instant warStartedAt,
        int territoryId,
        int playerKillCount,
        int questCount,
        int npcKillCount,
        int catapultKillCount,
        int wardCount,
        int onlineMinutes) {
    static CharacterTerritoryPoints of(UUID characterId, WarDeeds deeds) {
        return builder()
                .characterId(characterId)
                .warStartedAt(deeds.warStartedAt())
                .territoryId(deeds.territoryId())
                .playerKillCount(deeds.playerKills())
                .questCount(deeds.quests())
                .npcKillCount(deeds.npcKills())
                .catapultKillCount(deeds.catapultKills())
                .wardCount(deeds.wards())
                .onlineMinutes(deeds.minutes())
                .build();
    }

    public WarDeeds deeds() {
        return WarDeeds.builder()
                .warStartedAt(warStartedAt)
                .territoryId(territoryId)
                .playerKills(playerKillCount)
                .quests(questCount)
                .npcKills(npcKillCount)
                .catapultKills(catapultKillCount)
                .wards(wardCount)
                .minutes(onlineMinutes)
                .build();
    }
}
