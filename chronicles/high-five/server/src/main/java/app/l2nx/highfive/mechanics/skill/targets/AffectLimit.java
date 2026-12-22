/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill.targets;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.interfaces.ILocational;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Whom a skill takes when more are in its area than it may affect. */
public final class AffectLimit {
    private AffectLimit() {}

    /**
     * Adds the candidates in sight to the targets, those nearest to the centre when not all of them may be added.
     *
     * @param candidates that passed every other check; reordered
     * @param limit of all targets, those chosen before included; 0 for none
     * @param inSight asked last and of no more than it takes, as it is the dearest check
     */
    public static void fill(
            List<WorldObject> targets,
            List<Creature> candidates,
            int limit,
            ILocational centre,
            Predicate<Creature> inSight) {
        if ((limit > 0) && ((targets.size() + candidates.size()) > limit)) {
            candidates.sort(Comparator.comparingDouble(candidate -> candidate.calculateDistance3D(centre)));
        }

        for (Creature candidate : candidates) {
            if ((limit > 0) && (targets.size() >= limit)) {
                return;
            }

            if (inSight.test(candidate)) {
                targets.add(candidate);
            }
        }
    }
}
