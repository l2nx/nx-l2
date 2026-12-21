/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.highfive.repository.residence.model.CastleDoorUpgrade;
import app.l2nx.highfive.repository.residence.model.CastleFunctionRow;
import app.l2nx.highfive.repository.residence.model.CastleState;
import java.util.List;
import lombok.Builder;

/**
 * The rows of a castle the load read: they build the castle and are the first saved-rows of its aggregate.
 *
 * @param state {@code null} when the castle has no state row yet
 */
@Builder(toBuilder = true)
public record StoredCastle(CastleState state, List<CastleFunctionRow> functions, List<CastleDoorUpgrade> doorUpgrades) {
    public StoredCastle {
        functions = List.copyOf(functions);
        doorUpgrades = List.copyOf(doorUpgrades);
    }
}
