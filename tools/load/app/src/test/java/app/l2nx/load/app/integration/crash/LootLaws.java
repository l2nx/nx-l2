/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What monsters have left is never less than it was: it goes from the ground into a bag, from bag to bag and into a stack in
 * one commit. The laws hold for templates only the monsters of the test drop and nobody uses up. A start may take away what
 * lay on the ground.
 */
final class LootLaws {
    private static final String ITEMS = "game.items";

    private final Set<String> templates;
    private final Map<String, Piece> pieces = new HashMap<>();
    private boolean running;
    private String violation;

    LootLaws(Set<Integer> templates) {
        this.templates = templates.stream().map(String::valueOf).collect(Collectors.toUnmodifiableSet());
    }

    private record Piece(String template, long count) {}

    void accept(Commit commit) {
        final Map<String, Long> before = totals();
        commit.changes().forEach(this::apply);
        if (commit.marks().contains(StreamMark.STARTING)) {
            running = false;
        }
        if (commit.marks().contains(StreamMark.STARTED)) {
            running = true;
            return;
        }
        if (!running || violation != null) {
            return;
        }
        final Map<String, Long> after = totals();
        if (before.entrySet().stream().anyMatch(total -> after.getOrDefault(total.getKey(), 0L) < total.getValue())) {
            violation = "Commit %d (transaction %d): of what monsters left there was %s and is %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            before,
                            after,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    /** By template, wherever it is stored. */
    Map<String, Long> totals() {
        return pieces.values().stream()
                .collect(Collectors.groupingBy(Piece::template, Collectors.summingLong(Piece::count)));
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private void apply(RowChange change) {
        if (!change.table().equals(ITEMS)) {
            return;
        }
        final Map<String, String> row = change.columns();
        pieces.remove(row.get("id"));
        if (change.kind() != RowChange.Kind.DELETE && templates.contains(row.get("item_template_id"))) {
            pieces.put(row.get("id"), new Piece(row.get("item_template_id"), Long.parseLong(row.get("count"))));
        }
    }
}
