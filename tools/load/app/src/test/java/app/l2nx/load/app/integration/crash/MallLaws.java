/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * What is paid for with real money: in each commit the points of the account or the coins fall by the price of the purchases
 * recorded in it, as many pieces come as were bought, and the premium of the account grows by the days the adena in it pays for.
 */
final class MallLaws {
    static final int PRODUCT = 1_050_021;
    /** In points or in coins. */
    static final long PRICE_OF_THE_PRODUCT = 3;

    static final int COIN = 4_037;
    static final int PIECE = 22_025;
    static final long PRICE_OF_A_DAY = 1_000_000;

    /** The variable of the account. */
    static final String POINTS = "PRIME_POINTS";
    /** The end of the premium the account begins with, later than any run. */
    static final String PREMIUM_BEFORE = "2100-01-01 00:00:00+00";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ssx");

    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";
    private static final String VARIABLES = "game.account_variables";
    private static final String PREMIUMS = "game.account_premiums";
    private static final String PURCHASES = "game.prime_shop_transactions";

    private final Map<String, Piece> items = new HashMap<>();
    private String character;
    private String account;
    private long points;
    private long days;
    private long bought;
    private int purchases;
    private boolean begun;
    private String violation;

    private record Piece(int templateId, long count) {}

    /** @return the commit without what the customer holds, for the laws of all others */
    Commit accept(Commit commit) {
        final long pointsBefore = points;
        final long coinsBefore = held(COIN);
        final long daysBefore = days;
        final long boughtBefore = bought;
        final long adenaBefore = held(SeededItems.ADENA);
        final long piecesBefore = held(PIECE);
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final List<String> broken = new ArrayList<>();
            final long pieces = bought - boughtBefore;
            final long paid = pointsBefore - points + coinsBefore - held(COIN);
            expect(paid, pieces * PRICE_OF_THE_PRODUCT, "points and coins", broken);
            expect(held(PIECE) - piecesBefore, pieces, "pieces", broken);
            expect(adenaBefore - held(SeededItems.ADENA), (days - daysBefore) * PRICE_OF_A_DAY, "adena", broken);
            if (days < daysBefore) {
                broken.add("%d days of premium are gone".formatted(daysBefore - days));
            }
            if (!broken.isEmpty()) {
                violation = "Commit %d (transaction %d): %s\n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                String.join("; ", broken),
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
        }
        begun |= commit.marks().contains(StreamMark.CUSTOMER_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    private static void expect(long actual, long expected, String what, List<String> broken) {
        if (actual != expected) {
            broken.add("%s: %d instead of %d".formatted(what, actual, expected));
        }
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many were recorded. */
    int purchases() {
        return purchases;
    }

    /** Of premium that were bought. */
    long days() {
        return days;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private long held(int template) {
        return items.values().stream()
                .filter(piece -> piece.templateId() == template)
                .mapToLong(Piece::count)
                .sum();
    }

    /** @return whether it is about an item of the customer */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && MallClient.NAME.equals(row.get("name"))) {
                    character = row.get("id");
                    account = row.get("account_id");
                }
            }
            case VARIABLES -> {
                if (row.get("account_id").equals(account) && POINTS.equals(row.get("name"))) {
                    points = gone ? 0 : Long.parseLong(row.get("content"));
                }
            }
            case PREMIUMS -> {
                if (row.get("account_id").equals(account)) {
                    days = gone ? 0 : daysUntil(row.get("ends_at"));
                }
            }
            case PURCHASES -> {
                if (!gone && row.get("character_id").equals(character)) {
                    bought += Long.parseLong(row.get("quantity"));
                    purchases++;
                }
            }
            case ITEMS -> {
                final boolean theirs = items.remove(row.get("id")) != null;
                if (!gone && character != null && character.equals(row.get("owner_id"))) {
                    items.put(
                            row.get("id"),
                            new Piece(Integer.parseInt(row.get("item_template_id")), Long.parseLong(row.get("count"))));
                    return true;
                }
                return theirs;
            }
            default -> {}
        }
        return false;
    }

    private static long daysUntil(String end) {
        return Duration.between(OffsetDateTime.parse(PREMIUM_BEFORE, TIME), OffsetDateTime.parse(end, TIME))
                .toDays();
    }
}
