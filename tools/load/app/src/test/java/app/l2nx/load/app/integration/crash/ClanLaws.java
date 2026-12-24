/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.HeldClan;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * A clan that grows: each level is there with all that it costs, the SP and the item of the leader or the reputation of the
 * clan, and whatever else goes, an oath, an alliance, epaulettes or fame, comes back as the reputation it is worth. A licence
 * goes when the clan may summon an airship from then on.
 */
final class ClanLaws {
    static final int BLOOD_MARK = 1_419;
    static final int SEAL_OF_ASPIRATION = 3_870;
    static final int ALLIANCE_MANIFESTO = 3_874;
    static final int BLOOD_OATH = 9_910;
    static final int BLOOD_ALLIANCE = 9_911;
    static final int EPAULETTE = 9_912;
    static final int AIRSHIP_LICENCE = 13_559;

    static final long FAME = 1_000;
    static final long REPUTATION_FOR_FAME = 50;

    /** By the level the clan has before. The last level asks for a territory and is not reached. */
    static final Map<Integer, Price> LEVELS = Map.of(
            0, price(20_000, SeededItems.ADENA, 650_000, 0),
            1, price(100_000, SeededItems.ADENA, 2_500_000, 0),
            2, price(350_000, BLOOD_MARK, 1, 0),
            3, price(1_000_000, ALLIANCE_MANIFESTO, 1, 0),
            4, price(2_500_000, SEAL_OF_ASPIRATION, 1, 0),
            5, price(0, 0, 0, 5_000),
            6, price(0, 0, 0, 10_000),
            7, price(0, 0, 0, 20_000),
            8, price(0, BLOOD_OATH, 150, 40_000),
            9, price(0, BLOOD_ALLIANCE, 5, 40_000));

    /** By item. */
    static final Map<Integer, Exchange> EXCHANGES = Map.of(
            BLOOD_ALLIANCE, new Exchange("exchange-ba", 1, 500),
            BLOOD_OATH, new Exchange("exchange-bo", 10, 200),
            EPAULETTE, new Exchange("exchange-ke", 100, 20));

    private static final String CHARACTERS = "game.characters";
    private static final String CLANS = "game.clans";
    private static final String ITEMS = "game.items";
    private static final String AIRSHIPS = "game.airships";

    private final Map<String, Piece> items = new HashMap<>();
    private String leader;
    private String clan;
    private int level;
    private boolean airship;
    private long reputation;
    private long sp;
    private long fame;
    private int growths;
    private boolean begun;
    private String violation;

    /** @param item 0 for none */
    @Builder(toBuilder = true)
    record Price(long sp, int item, long count, long reputation) {}

    record Exchange(String event, long count, long reputation) {}

    private record Piece(int templateId, long count) {}

    private static Price price(long sp, int item, long count, long reputation) {
        return new Price(sp, item, count, reputation);
    }

    /** @return the commit without what the leader holds, for the laws of all others */
    Commit accept(Commit commit) {
        final HeldClan before = state();
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final HeldClan after = state();
            growths += Math.max(0, after.level() - before.level());
            final List<String> broken = broken(before, after);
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
        begun |= commit.marks().contains(StreamMark.LEADER_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    private static List<String> broken(HeldClan before, HeldClan after) {
        final List<String> broken = new ArrayList<>();
        if (after.level() < before.level()) {
            broken.add("the level falls from %d to %d".formatted(before.level(), after.level()));
        }
        long spOfLevels = 0;
        long reputationOfLevels = 0;
        final Map<Integer, Long> itemsPaid = new HashMap<>();
        for (int reached = before.level(); reached < after.level(); reached++) {
            final Price price = LEVELS.get(reached);
            spOfLevels += price.sp();
            reputationOfLevels += price.reputation();
            itemsPaid.merge(price.item(), price.count(), Long::sum);
        }
        expect(before.sp() - after.sp(), spOfLevels, "SP", broken);
        if (before.airship() && !after.airship()) {
            broken.add("the clan may summon its airship no longer");
        } else if (after.airship() && !before.airship()) {
            itemsPaid.merge(AIRSHIP_LICENCE, 1L, Long::sum);
        }

        final long fameSpent = before.fame() - after.fame();
        expectWhole(fameSpent, FAME, "fame", broken);
        long earned = fameSpent / FAME * REPUTATION_FOR_FAME;
        final TreeSet<Integer> templates = new TreeSet<>(before.items().keySet());
        templates.addAll(after.items().keySet());
        for (int template : templates) {
            final long spent = before.held(template) - after.held(template) - itemsPaid.getOrDefault(template, 0L);
            final Exchange exchange = EXCHANGES.get(template);
            if (exchange == null) {
                expect(spent, 0, "pieces of the item " + template + " beside what they have paid for", broken);
            } else {
                expectWhole(spent, exchange.count(), "pieces of the item " + template, broken);
                earned += spent / exchange.count() * exchange.reputation();
            }
        }
        expect(after.reputation() - before.reputation(), earned - reputationOfLevels, "reputation", broken);
        return broken;
    }

    private static void expect(long actual, long expected, String what, List<String> broken) {
        if (actual != expected) {
            broken.add("%s: %d instead of %d".formatted(what, actual, expected));
        }
    }

    private static void expectWhole(long spent, long atOnce, String what, List<String> broken) {
        if (spent < 0 || spent % atOnce != 0) {
            broken.add("%s: %d are gone, which are not whole exchanges of %d".formatted(what, spent, atOnce));
        }
    }

    private HeldClan state() {
        return HeldClan.builder()
                .level(level)
                .airship(airship)
                .reputation(reputation)
                .sp(sp)
                .fame(fame)
                .items(items.values().stream().collect(Collectors.toMap(Piece::templateId, Piece::count, Long::sum)))
                .build();
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many levels the clan has grown. */
    int growths() {
        return growths;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    /** @return whether it is about an item of the leader */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && ClanClient.NAME.equals(row.get("name"))) {
                    leader = row.get("id");
                    sp = Long.parseLong(row.get("sp"));
                    fame = Long.parseLong(row.get("fame"));
                }
            }
            case CLANS -> {
                if (!gone && leader != null && leader.equals(row.get("leader_character_id"))) {
                    clan = row.get("id");
                    level = Integer.parseInt(row.get("clan_level"));
                    reputation = Long.parseLong(row.get("reputation_score"));
                }
            }
            case AIRSHIPS -> {
                if (row.get("clan_id").equals(clan)) {
                    airship = !gone;
                }
            }
            case ITEMS -> {
                final boolean theirs = items.remove(row.get("id")) != null;
                if (!gone && leader != null && leader.equals(row.get("owner_id"))) {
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
}
