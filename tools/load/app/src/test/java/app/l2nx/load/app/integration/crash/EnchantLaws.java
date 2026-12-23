/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What must hold after every commit for a character who only enchants: the scrolls that are gone, the levels of the
 * necklaces and the crystals explain each other. A commit may hold several enchants, so the laws look for the attempts,
 * necklace by necklace, that use exactly these scrolls and leave exactly these levels and crystals.
 */
final class EnchantLaws {
    /** Of grade C, for the scrolls of armour. */
    static final int NECKLACE = 915;

    static final int SCROLL = 952;
    static final int BLESSED_SCROLL = 6574;
    static final int CRYSTAL = 1459;
    /** No enchant fails below it. */
    static final int SAFE_LEVEL = 3;

    /** Of the necklace in the datapack, and of its grade for each level. */
    private static final int CRYSTALS = 64;

    private static final int CRYSTALS_PER_LEVEL = 6;

    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";

    private final String name;
    private final Map<String, Integer> levels = new HashMap<>();
    private final Map<String, Long> scrolls = new HashMap<>();
    private final Map<String, Long> blessedScrolls = new HashMap<>();
    private final Map<String, Long> crystals = new HashMap<>();
    private String character;
    private State before;
    private String violation;

    EnchantLaws(String name) {
        this.name = name;
    }

    /** What a necklace of this level breaks into. */
    static int crystalsOf(int level) {
        final int whole = CRYSTALS + CRYSTALS_PER_LEVEL * (level > 3 ? 3 * level - 6 : level);
        return whole - (CRYSTALS + 1) / 2;
    }

    void accept(Commit commit) {
        commit.changes().forEach(this::apply);
        final State now = new State(Map.copyOf(levels), sum(scrolls), sum(blessedScrolls), sum(crystals));
        if (commit.marks().contains(StreamMark.ENCHANTER_STORED)) {
            before = now;
        }
        if (before == null || violation != null || now.equals(before)) {
            return;
        }
        if (!isExplained(before, now)) {
            violation = "Commit %d (transaction %d): no enchants lead from %s to %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            before.without(now),
                            now.without(before),
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
        before = now;
    }

    boolean hasBegun() {
        return before != null;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        if (change.table().equals(CHARACTERS) && !gone && row.get("name").equals(name)) {
            character = row.get("id");
        }
        if (!change.table().equals(ITEMS)) {
            return;
        }
        final String id = row.get("id");
        levels.remove(id);
        scrolls.remove(id);
        blessedScrolls.remove(id);
        crystals.remove(id);
        if (gone || character == null || !character.equals(row.get("owner_id"))) {
            return;
        }
        final long count = Long.parseLong(row.get("count"));
        switch (Integer.parseInt(row.get("item_template_id"))) {
            case NECKLACE -> levels.put(id, Integer.parseInt(row.get("enchant_level")));
            case SCROLL -> scrolls.put(id, count);
            case BLESSED_SCROLL -> blessedScrolls.put(id, count);
            case CRYSTAL -> crystals.put(id, count);
            default -> {}
        }
    }

    private static long sum(Map<String, Long> stacks) {
        return stacks.values().stream().mapToLong(Long::longValue).sum();
    }

    private static boolean isExplained(State before, State now) {
        final Cost whole = new Cost(
                before.scrolls - now.scrolls,
                before.blessedScrolls - now.blessedScrolls,
                now.crystals - before.crystals);
        if (whole.scrolls < 0
                || whole.blessedScrolls < 0
                || !before.levels.keySet().containsAll(now.levels.keySet())) {
            return false;
        }
        Set<Cost> sums = Set.of(new Cost(0, 0, 0));
        for (Map.Entry<String, Integer> necklace : before.levels.entrySet()) {
            final Set<Cost> ways = ways(necklace.getValue(), now.levels.get(necklace.getKey()), whole);
            final Set<Cost> next = new HashSet<>();
            sums.forEach(
                    sum -> ways.stream().map(sum::plus).filter(whole::covers).forEach(next::add));
            sums = next;
        }
        return sums.contains(whole);
    }

    /**
     * What it can cost to bring one necklace from a level to another.
     *
     * @param to {@code null} when it is broken
     */
    private static Set<Cost> ways(int from, Integer to, Cost most) {
        final Set<Cost> ways = new HashSet<>();
        final Set<Attempts> seen = new HashSet<>();
        final Deque<Attempts> open = new ArrayDeque<>();
        open.add(new Attempts(from, new Cost(0, 0, 0)));
        while (!open.isEmpty()) {
            final Attempts attempts = open.remove();
            final Cost cost = attempts.cost;
            if (!most.covers(cost) || !seen.add(attempts)) {
                continue;
            }
            if (to == null) {
                ways.add(cost.plus(new Cost(1, 0, crystalsOf(attempts.level))));
            } else if (to == attempts.level) {
                ways.add(cost);
            }
            open.add(new Attempts(attempts.level + 1, cost.plus(new Cost(1, 0, 0))));
            open.add(new Attempts(attempts.level + 1, cost.plus(new Cost(0, 1, 0))));
            open.add(new Attempts(0, cost.plus(new Cost(0, 1, 0))));
        }
        return ways;
    }

    private record State(Map<String, Integer> levels, long scrolls, long blessedScrolls, long crystals) {
        /** For the reader: only the necklaces the other state does not have like this. */
        private State without(State other) {
            final Map<String, Integer> own = new HashMap<>(levels);
            own.entrySet().removeAll(other.levels.entrySet());
            return new State(own, scrolls, blessedScrolls, crystals);
        }
    }

    private record Attempts(int level, Cost cost) {}

    private record Cost(long scrolls, long blessedScrolls, long crystals) {
        private Cost plus(Cost other) {
            return new Cost(scrolls + other.scrolls, blessedScrolls + other.blessedScrolls, crystals + other.crystals);
        }

        private boolean covers(Cost part) {
            return part.scrolls <= scrolls && part.blessedScrolls <= blessedScrolls && part.crystals <= crystals;
        }
    }
}
