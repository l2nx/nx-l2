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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a lord, its clan and a grower of its manor have, with the treasury of the castle, changes in each commit by exactly
 * the price of the gates, the functions and the period of the manor that change in it. Moving adena into the treasury or out
 * of it changes nothing, nor does buying seeds of the manor ({@link ManorLaws}), and nothing that was paid
 * for goes away. A function has the end of the period that was paid in the commit that has it: a server killed after a commit
 * without it would ask for the fee again. A Blood Alliance of the clan is one in the bag of the lord or its Blood Oaths, never both
 * and never none.
 */
final class LordLaws {
    /** The two doors of each kind of gate of the castle of Dion: the outer ones, the inner ones and the wall. */
    static final Map<Integer, Set<Integer>> GATES = Map.of(
            1, Set.of(20_220_001, 20_220_002),
            2, Set.of(20_220_005, 20_220_006),
            3, Set.of(20_220_003, 20_220_004));

    /** By kind of gate and level. */
    static final Map<Integer, Map<Integer, Long>> GATE_PRICES = Map.of(
            1, Map.of(2, 3_000_000L, 3, 4_000_000L, 5, 5_000_000L),
            2, Map.of(2, 750_000L, 3, 900_000L, 5, 1_000_000L),
            3, Map.of(2, 1_600_000L, 3, 1_800_000L, 5, 2_000_000L));

    /** By function and level: HP, MP and experience. */
    static final Map<Integer, Map<Integer, Long>> FUNCTION_FEES = Map.of(
            2, Map.of(300, 12_000L, 400, 20_000L),
            3, Map.of(40, 45_000L, 50, 65_000L),
            4, Map.of(45, 63_000L, 50, 70_000L));

    /** Blood Oaths for a Blood Alliance. */
    static final int OATHS = 30;

    static final Map<Integer, String> FUNCTION_LINKS = Map.of(2, "HP", 3, "MP", 4, "XP");

    private static final String CHARACTERS = "game.characters";
    private static final String CLANS = "game.clans";
    private static final String ITEMS = "game.items";
    private static final String CASTLES = "game.castle_states";
    private static final String DOORS = "game.castle_door_upgrades";
    private static final String FUNCTIONS = "game.castle_functions";

    private final Set<String> names;
    private final int castle;
    private final ManorLaws manor;

    /** The lord, the clan and the grower. */
    private final Set<String> owners = new HashSet<>();

    private final Map<String, Piece> items = new HashMap<>();
    private final Map<Integer, Integer> doors = new HashMap<>();
    private final Map<Integer, Integer> functions = new HashMap<>();
    /** Those whose row has no end of a period. */
    private final Set<Integer> functionsWithoutAnEnd = new HashSet<>();

    private long treasury;
    /** Of the clan. */
    private long earned;

    private int exchanges;
    private int purchases;
    private boolean begun;
    private String violation;

    private record Piece(int templateId, long count) {}

    LordLaws(Set<String> names, int castle) {
        this.names = Set.copyOf(names);
        this.castle = castle;
        manor = new ManorLaws(castle);
    }

    /** @return the commit without what they hold, for the laws of all others */
    Commit accept(Commit commit) {
        final long before = total();
        final long funds = treasury;
        final long bloodBefore = blood();
        final long oathsBefore = held().getOrDefault(ClanLaws.BLOOD_OATH, 0L);
        final ManorLaws.State manorBefore = manor.state(held());
        final Map<Integer, Integer> doorsBefore = Map.copyOf(doors);
        final Map<Integer, Integer> functionsBefore = Map.copyOf(functions);
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final List<String> broken = new ArrayList<>();
            final long paid = priceOfGates(doorsBefore, broken)
                    + priceOfFunctions(functionsBefore, broken)
                    + manor.price(manorBefore, manor.state(held()), funds, broken);
            if (before - total() != paid) {
                broken.add(
                        "the lord, the clan, the grower and the treasury have %d adena less, and what was bought costs %d"
                                .formatted(before - total(), paid));
            }
            if (blood() != bloodBefore) {
                broken.add("Blood Alliances worth %d Blood Oaths are worth %d now".formatted(bloodBefore, blood()));
            }
            if (held().getOrDefault(ClanLaws.BLOOD_OATH, 0L) != oathsBefore) {
                exchanges++;
            }
            if (!functionsWithoutAnEnd.isEmpty()) {
                broken.add("the functions %s have no end of the period that is paid".formatted(functionsWithoutAnEnd));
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
        begun |= commit.marks().contains(StreamMark.LORD_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    private long priceOfGates(Map<Integer, Integer> before, List<String> broken) {
        long price = 0;
        for (Map.Entry<Integer, Set<Integer>> gate : GATES.entrySet()) {
            final Set<Integer> levels = levelsOf(gate.getValue(), doors);
            if (levels.size() != 1) {
                broken.add("the two doors of gate %d are not of one level: %s".formatted(gate.getKey(), doors));
            } else if (!levels.equals(levelsOf(gate.getValue(), before))) {
                final int level = levels.iterator().next();
                if (level == 0) {
                    broken.add("the gate %d is as weak as at first again".formatted(gate.getKey()));
                } else {
                    price += GATE_PRICES.get(gate.getKey()).get(level);
                    purchases++;
                }
            }
        }
        return price;
    }

    private static Set<Integer> levelsOf(Set<Integer> gate, Map<Integer, Integer> levels) {
        return gate.stream().map(door -> levels.getOrDefault(door, 0)).collect(Collectors.toSet());
    }

    private long priceOfFunctions(Map<Integer, Integer> before, List<String> broken) {
        long price = 0;
        for (Map.Entry<Integer, Map<Integer, Long>> fees : FUNCTION_FEES.entrySet()) {
            final Integer level = functions.get(fees.getKey());
            final Integer levelBefore = before.get(fees.getKey());
            if (level == null && levelBefore != null) {
                broken.add("the function %d is gone".formatted(fees.getKey()));
            } else if (level != null && !level.equals(levelBefore)) {
                price += fees.getValue().get(level);
                purchases++;
            }
        }
        return price;
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many gates and functions were bought. */
    int purchases() {
        return purchases;
    }

    /** How many commits have exchanged a Blood Alliance. */
    int exchanges() {
        return exchanges;
    }

    /** How many periods of the manor have begun. */
    int periods() {
        return manor.periods();
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private long total() {
        return treasury + held().getOrDefault(SeededItems.ADENA, 0L);
    }

    /** In Blood Oaths. */
    private long blood() {
        final Map<Integer, Long> held = held();
        return (earned + held.getOrDefault(ClanLaws.BLOOD_ALLIANCE, 0L)) * OATHS
                + held.getOrDefault(ClanLaws.BLOOD_OATH, 0L);
    }

    private Map<Integer, Long> held() {
        return items.values().stream().collect(Collectors.toMap(Piece::templateId, Piece::count, Long::sum));
    }

    /** @return whether it is about an item of theirs */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        manor.apply(change);
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && names.contains(row.get("name"))) {
                    owners.add(row.get("id"));
                }
            }
            case CLANS -> {
                if (!gone && owners.contains(row.get("leader_character_id"))) {
                    owners.add(row.get("id"));
                    earned = Long.parseLong(row.get("blood_alliance_count"));
                }
            }
            case CASTLES -> {
                if (!gone && Integer.parseInt(row.get("castle_id")) == castle) {
                    treasury = Long.parseLong(row.get("treasury"));
                }
            }
            case DOORS -> put(doors, Integer.parseInt(row.get("door_id")), gone ? null : row.get("hp_ratio"));
            case FUNCTIONS -> {
                if (Integer.parseInt(row.get("castle_id")) == castle) {
                    final int function = Integer.parseInt(row.get("function_type"));
                    put(functions, function, gone ? null : row.get("function_level"));
                    if (gone || row.get("ends_at") != null) {
                        functionsWithoutAnEnd.remove(function);
                    } else {
                        functionsWithoutAnEnd.add(function);
                    }
                }
            }
            case ITEMS -> {
                final boolean theirs = items.remove(row.get("id")) != null;
                if (!gone && owners.contains(row.get("owner_id"))) {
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

    /** @param level {@code null} when the row is gone */
    private static void put(Map<Integer, Integer> levels, int key, String level) {
        if (level == null) {
            levels.remove(key);
        } else {
            levels.put(key, Integer.valueOf(level));
        }
    }
}
