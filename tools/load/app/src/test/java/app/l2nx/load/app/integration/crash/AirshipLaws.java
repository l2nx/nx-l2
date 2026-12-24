/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The stones for an airship go in the commit that says it is paid for, and at no other time. Wherever it is with its captain,
 * the captain is stored ashore: no airship outlives the server.
 */
final class AirshipLaws {
    /** Nobody else in the test has one. */
    static final int STONE = 13_277;

    static final int PRICE = 5;

    /** Where the airship puts its passengers ashore, and where the captain begins. */
    static final int SHORE_X = -247_746;

    static final int SHORE_Y = 251_079;
    static final int SHORE_Z = 4_328;

    private final Map<String, Long> bag = new HashMap<>();
    private String captain;
    private String clan;
    private String place;
    private boolean paid;
    private int summons;
    private int putAway;
    private boolean begun;
    private String violation;

    void accept(Commit commit) {
        final long stonesBefore = stones();
        final boolean paidBefore = paid;
        commit.changes().forEach(this::apply);
        if (begun && violation == null) {
            final boolean summoned = paid && !paidBefore;
            final long taken = stonesBefore - stones();
            final List<String> broken = new ArrayList<>();
            if (taken != (summoned ? PRICE : 0)) {
                broken.add("%d stones go, and the airship is %s"
                        .formatted(taken, summoned ? "paid for" : paid ? "paid for already" : "not paid for"));
            }
            if (!place.equals(SHORE_X + " " + SHORE_Y)) {
                broken.add("the captain is stored at " + place);
            }
            if (!broken.isEmpty()) {
                violation = "Commit %d (transaction %d): %s%n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                String.join("; ", broken),
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
            summons += summoned ? 1 : 0;
            putAway += paidBefore && !paid ? 1 : 0;
        }
        begun |= commit.marks().contains(StreamMark.CAPTAIN_STORED);
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many were paid for. */
    int summons() {
        return summons;
    }

    int putAway() {
        return putAway;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private long stones() {
        return bag.values().stream().mapToLong(Long::longValue).sum();
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case "game.characters" -> {
                if (!gone && CaptainClient.NAME.equals(row.get("name"))) {
                    captain = row.get("id");
                    clan = row.get("clan_id");
                    place = row.get("x") + " " + row.get("y");
                }
            }
            case "game.airships" -> {
                if (!gone && row.get("clan_id").equals(clan)) {
                    paid = Boolean.parseBoolean(row.get("summon_paid"));
                }
            }
            case "game.items" -> {
                bag.remove(row.get("id"));
                if (!gone
                        && captain != null
                        && captain.equals(row.get("owner_id"))
                        && Integer.parseInt(row.get("item_template_id")) == STONE) {
                    bag.put(row.get("id"), Long.parseLong(row.get("count")));
                }
            }
            default -> {}
        }
    }
}
