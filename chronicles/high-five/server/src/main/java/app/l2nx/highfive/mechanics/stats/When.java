/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import app.l2nx.highfive.entity.actor.enums.creature.Position;
import java.util.Set;
import java.util.function.BooleanSupplier;

public sealed interface When {
    /** Changes only with the worn items: see {@link Stats#equipmentChanged()}. */
    record Worn(BooleanSupplier holds) implements When {}

    record State(BooleanSupplier holds) implements When {}

    record From(Set<Position> positions) implements When {}
}
