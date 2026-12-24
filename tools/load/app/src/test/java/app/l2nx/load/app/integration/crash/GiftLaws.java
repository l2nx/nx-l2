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
import java.util.stream.Collectors;

/** A piece of a dimensional item is with the merchant or in the bag of the character it waits for, never both and never neither. */
final class GiftLaws {
    /** A scroll nobody else in the test has. */
    static final int ITEM = 13_021;

    private final Map<String, Long> bag = new HashMap<>();
    private final Map<String, Long> waiting = new HashMap<>();
    private String character;
    private int deliveries;
    private int emptied;
    private boolean begun;
    private String violation;

    void accept(Commit commit) {
        final long before = total();
        final long inTheBag = sum(bag);
        final int lines = waiting.size();
        commit.changes().forEach(this::apply);
        if (begun && violation == null) {
            if (total() != before) {
                violation = "Commit %d (transaction %d): %d pieces wait or are taken, %d before%n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                total(),
                                before,
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
            deliveries += sum(bag) > inTheBag ? 1 : 0;
            emptied += lines - waiting.size();
        }
        begun |= commit.marks().contains(StreamMark.GIFTS_STORED);
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many commits have pieces that were taken. */
    int deliveries() {
        return deliveries;
    }

    /** How many lines were taken to the last piece. */
    int emptied() {
        return emptied;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private long total() {
        return sum(bag) + sum(waiting);
    }

    private static long sum(Map<String, Long> pieces) {
        return pieces.values().stream().mapToLong(Long::longValue).sum();
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case "game.characters" -> {
                if (!gone && GiftClient.NAME.equals(row.get("name"))) {
                    character = row.get("id");
                }
            }
            case "game.items" -> {
                bag.remove(row.get("id"));
                if (!gone
                        && character != null
                        && character.equals(row.get("owner_id"))
                        && Integer.parseInt(row.get("item_template_id")) == ITEM) {
                    bag.put(row.get("id"), Long.parseLong(row.get("count")));
                }
            }
            case "game.character_premium_items" -> {
                if (character != null && character.equals(row.get("character_id"))) {
                    waiting.remove(row.get("item_num"));
                    if (!gone) {
                        waiting.put(row.get("item_num"), Long.parseLong(row.get("item_count")));
                    }
                }
            }
            default -> {}
        }
    }
}
