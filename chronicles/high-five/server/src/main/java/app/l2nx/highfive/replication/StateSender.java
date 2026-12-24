/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.highfive.entity.actor.Damageable;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Puts the changed state of a creature on the wire. Goes once the changes are view events with a mapper each. */
@FunctionalInterface
public interface StateSender {
    void send(Damageable shown, Set<StateChange> changes);

    /**
     * What everybody in its view is to one player, {@link StateChange#RELATIONS}, where one send may be thousands of answers.
     *
     * @return sends a part at each call, and says whether there are more
     */
    default BooleanSupplier relationsOf(Damageable viewer) {
        return () -> {
            send(viewer, Set.of(StateChange.RELATIONS));
            return false;
        };
    }
}
