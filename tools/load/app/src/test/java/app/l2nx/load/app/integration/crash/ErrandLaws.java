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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A dwarf goes from one of two places to the other and back, and is where the fares of a commit have brought it. It is of the next class in the commit that takes the
 * proof and brings the coupons, and a coupon goes in the commit that brings its weapon.
 */
final class ErrandLaws {
    static final long FARE = 1_009;
    /** A ring of raven. */
    static final int PROOF = 1_642;

    static final int COUPON = 8_869;
    static final int COUPONS_OF_A_TRANSFER = 15;
    /** A shadow two-handed sword. */
    static final int WEAPON = 8_821;

    static final int DWARVEN_FIGHTER = 53;
    static final int SCAVENGER = 54;

    private static final Set<Integer> COUNTED = Set.of(SeededItems.ADENA, PROOF, COUPON, WEAPON);

    private final Map<String, Piece> items = new HashMap<>();
    private String dwarf;
    private Self self;
    private int journeys;
    private int transfers;
    private int exchanges;
    private boolean begun;
    /** The test puts everybody at a place before a start. */
    private boolean starting;

    private String violation;

    private record Piece(int templateId, long count) {}

    /** The height is left out: a start may put a character on the ground. */
    private record Self(String x, String y, int classId) {
        private boolean isAtThePlaceOf(Self other) {
            return x.equals(other.x) && y.equals(other.y);
        }
    }

    /** @return the commit without what it holds, for the laws of all others */
    Commit accept(Commit commit) {
        final Map<Integer, Long> before = held();
        final Self selfBefore = self;
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        starting |= commit.marks().contains(StreamMark.STARTING);
        if (begun && violation == null) {
            final String broken = broken(selfBefore, before, held());
            if (broken != null) {
                violation = "Commit %d (transaction %d): %s%n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                broken,
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
        }
        starting &= !commit.marks().contains(StreamMark.STARTED);
        begun |= commit.marks().contains(StreamMark.ERRANDS_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    /** @return what is wrong, {@code null} for nothing */
    private String broken(Self selfBefore, Map<Integer, Long> before, Map<Integer, Long> now) {
        final long fares = gain(SeededItems.ADENA, now, before);
        final boolean hasMoved = !starting && !self.isAtThePlaceOf(selfBefore);
        if (fares < 0 || fares % FARE != 0 || hasMoved != (fares / FARE % 2 == 1)) {
            return "%d adena for the way from %s to %s".formatted(fares, selfBefore, self);
        }
        final boolean isTransferred = self.classId() != selfBefore.classId();
        final long weapons = gain(WEAPON, before, now);
        if (gain(PROOF, now, before) != (isTransferred ? 1 : 0)
                || weapons < 0
                || gain(COUPON, before, now) != (isTransferred ? COUPONS_OF_A_TRANSFER : 0) - weapons) {
            return "from class %d to %d with %s before and %s now"
                    .formatted(selfBefore.classId(), self.classId(), before, now);
        }
        journeys += fares > 0 ? 1 : 0;
        transfers += isTransferred ? 1 : 0;
        exchanges += weapons > 0 ? 1 : 0;
        return null;
    }

    private static long gain(int templateId, Map<Integer, Long> from, Map<Integer, Long> to) {
        return to.getOrDefault(templateId, 0L) - from.getOrDefault(templateId, 0L);
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many commits have a fare. */
    int journeys() {
        return journeys;
    }

    int transfers() {
        return transfers;
    }

    /** How many commits have given a coupon. */
    int exchanges() {
        return exchanges;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private Map<Integer, Long> held() {
        return items.values().stream().collect(Collectors.toMap(Piece::templateId, Piece::count, Long::sum));
    }

    /** @return whether it is about an item of the dwarf */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        if (change.table().equals("game.characters")) {
            if (!gone && ErrandClient.NAME.equals(row.get("name"))) {
                dwarf = row.get("id");
                self = new Self(row.get("x"), row.get("y"), Integer.parseInt(row.get("class_id")));
            }
            return false;
        }
        if (!change.table().equals("game.items")) {
            return false;
        }
        final boolean its = items.remove(row.get("id")) != null;
        if (gone || dwarf == null || !dwarf.equals(row.get("owner_id"))) {
            return its;
        }
        final int templateId = Integer.parseInt(row.get("item_template_id"));
        if (!COUNTED.contains(templateId)) {
            return its;
        }
        items.put(row.get("id"), new Piece(templateId, Long.parseLong(row.get("count"))));
        return true;
    }
}
