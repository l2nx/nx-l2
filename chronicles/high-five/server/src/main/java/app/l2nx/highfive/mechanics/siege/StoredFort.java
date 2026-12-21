/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.highfive.repository.residence.model.FortDoorUpgrade;
import app.l2nx.highfive.repository.residence.model.FortFunctionRow;
import app.l2nx.highfive.repository.residence.model.FortState;
import java.util.List;
import lombok.Builder;

/**
 * The rows of a fort the load read: they build the fort and are the first saved-rows of its aggregate.
 *
 * @param state {@code null} when the fort has no state row yet
 */
@Builder(toBuilder = true)
public record StoredFort(FortState state, List<FortFunctionRow> functions, List<FortDoorUpgrade> doorUpgrades) {
    public StoredFort {
        functions = List.copyOf(functions);
        doorUpgrades = List.copyOf(doorUpgrades);
    }
}
