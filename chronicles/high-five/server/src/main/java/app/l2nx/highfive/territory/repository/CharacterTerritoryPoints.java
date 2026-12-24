/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.repository;

import app.l2nx.highfive.territory.model.WarPoints;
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
    static CharacterTerritoryPoints of(UUID characterId, WarPoints points) {
        return builder()
                .characterId(characterId)
                .warStartedAt(points.warStartedAt())
                .territoryId(points.territoryId())
                .playerKillCount(points.playerKills())
                .questCount(points.quests())
                .npcKillCount(points.npcKills())
                .catapultKillCount(points.catapultKills())
                .wardCount(points.wards())
                .onlineMinutes(points.minutes())
                .build();
    }

    public WarPoints points() {
        return WarPoints.builder()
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
