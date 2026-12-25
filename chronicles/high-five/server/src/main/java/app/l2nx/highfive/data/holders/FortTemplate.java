/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.holders;

import java.util.List;
import lombok.Builder;
import lombok.Singular;

/**
 * @param type 0 small, 1 large
 */
@Builder(toBuilder = true)
public record FortTemplate(
        int id,
        String name,
        int type,
        @Singular List<CommanderPlace> commanders,
        @Singular List<FlagPlace> flags,
        @Singular List<SiegeGuardSpawn> siegeGuards,
        @Singular List<FortSpawn> spawns) {}
