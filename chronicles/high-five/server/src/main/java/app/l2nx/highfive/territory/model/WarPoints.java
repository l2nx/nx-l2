/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.time.Instant;
import lombok.Builder;

/**
 * What a character has done for a territory in one war.
 *
 * @param warStartedAt {@code null} in {@link #NONE} only
 * @param wards enemy wards brought home
 * @param minutes in the game during the war
 */
@Builder(toBuilder = true)
public record WarPoints(
        Instant warStartedAt,
        int territoryId,
        int playerKills,
        int quests,
        int npcKills,
        int catapultKills,
        int wards,
        int minutes) {
    public static final WarPoints NONE = builder().build();
    public static final ComponentKey<WarPoints> KEY = ComponentKey.of(WarPoints.class);
}
