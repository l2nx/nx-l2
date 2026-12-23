/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A kill in a war of two clans moves points from one to the other in one commit. The laws hold for clans whose points nothing
 * else changes, and which have some left: one without points loses none, and its enemy gets none.
 */
final class ReputationLaws {
    private static final String CLANS = "game.clans";

    private final Set<String> names;
    private final Map<String, Integer> points = new HashMap<>();
    private Integer sum;
    private int moves;
    private String violation;

    ReputationLaws(Collection<String> names) {
        this.names = Set.copyOf(names);
    }

    void accept(Commit commit) {
        final Map<String, Integer> earlier = Map.copyOf(points);
        for (RowChange change : commit.changes()) {
            final String name = change.columns().get("name");
            if (change.table().equals(CLANS) && change.kind() != RowChange.Kind.DELETE && names.contains(name)) {
                points.put(name, Integer.valueOf(change.columns().get("reputation_score")));
            }
        }
        if (commit.marks().contains(StreamMark.MORTALS_STORED)) {
            sum = sum();
            return;
        }
        if (sum == null || violation != null || earlier.equals(points)) {
            return;
        }
        moves++;
        if (sum() != sum) {
            violation = "Commit %d (transaction %d): the points of the clans at war were %s and are %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            earlier,
                            points,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    /** How many commits have moved points. */
    int moves() {
        return moves;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private int sum() {
        return points.values().stream().mapToInt(Integer::intValue).sum();
    }
}
