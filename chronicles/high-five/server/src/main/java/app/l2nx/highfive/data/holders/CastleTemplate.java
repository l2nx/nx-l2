/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.holders;

import java.util.List;
import lombok.Builder;
import lombok.Singular;

/**
 * @param maxMercenaries the most the owner may hire, 0 for none
 * @param flameTowers by their number: a trap that was improved is saved by the place of its tower here
 * @param siegeGuards spawned while the castle has no owner; an owned castle spawns its hired mercenaries instead
 */
@Builder(toBuilder = true)
public record CastleTemplate(
        int id,
        String name,
        int maxMercenaries,
        @Singular List<TowerPlace> controlTowers,
        @Singular List<TowerPlace> flameTowers,
        @Singular List<SiegeGuardSpawn> siegeGuards) {}
