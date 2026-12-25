/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.interfaces.ILocational;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/** Whom of those within its range a skill reaches when it may not reach them all. */
public final class Reach {
    private Reach() {}

    /**
     * Adds to the targets until there are as many as the limit: the selected one first, then the nearest to the centre.
     *
     * @param targets those that are certain already; they count for the limit
     * @param limit 0 for a skill without one
     * @param selected {@code null} for nobody
     * @param counts asked from the nearest on and only until the limit is full: it may look for a line of sight
     */
    public static <T extends WorldObject> void fill(
            List<WorldObject> targets,
            ILocational centre,
            List<T> inRange,
            int limit,
            WorldObject selected,
            Predicate<? super T> counts) {
        fillByRank(targets, centre, inRange, limit, candidate -> candidate == selected ? 0 : 1, counts);
    }

    /**
     * Adds to the targets until there are as many as the limit.
     *
     * @param rank the lowest comes first, and of equal ones the nearest to the centre
     */
    public static <T extends WorldObject> void fillByRank(
            List<WorldObject> targets,
            ILocational centre,
            List<T> inRange,
            int limit,
            ToDoubleFunction<? super T> rank,
            Predicate<? super T> counts) {
        if ((limit <= 0) || (targets.size() + inRange.size() <= limit)) {
            for (T candidate : inRange) {
                if (counts.test(candidate)) {
                    targets.add(candidate);
                }
            }
            return;
        }
        if (targets.size() >= limit) {
            return;
        }

        final List<Candidate<T>> candidates = new ArrayList<>(inRange.size());
        for (T candidate : inRange) {
            candidates.add(
                    new Candidate<>(candidate, rank.applyAsDouble(candidate), candidate.calculateDistance3D(centre)));
        }
        // Made of the whole list a queue costs one walk over it, and each of the few taken the depth of a tree.
        final PriorityQueue<Candidate<T>> first = new PriorityQueue<>(candidates);
        while ((targets.size() < limit) && !first.isEmpty()) {
            final T candidate = first.poll().object();
            if (counts.test(candidate)) {
                targets.add(candidate);
            }
        }
    }

    private record Candidate<T>(T object, double rank, double distance) implements Comparable<Candidate<T>> {
        @Override
        public int compareTo(Candidate<T> other) {
            final int byRank = Double.compare(rank, other.rank);
            return byRank == 0 ? Double.compare(distance, other.distance) : byRank;
        }
    }
}
