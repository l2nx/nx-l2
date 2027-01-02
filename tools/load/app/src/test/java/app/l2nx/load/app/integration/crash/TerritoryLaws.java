/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A territory war is under way as long as its row says so. The commit that ends it holds all of its end: the next war is planned,
 * nobody is registered, no gate lies in ruins, nothing stands that a clan has put up. While it is under way, whatever a crash
 * comes between, what has fallen stays so and what was counted stays counted.
 */
final class TerritoryLaws {
    private static final String WARS = "game.territory_wars";
    private static final String REGISTERED = "game.territory_registrations";
    private static final String STATES = "game.territory_states";
    private static final String RUINS = "game.territory_war_ruins";
    private static final String HEADQUARTERS = "game.territory_war_headquarters";
    private static final String TRUE = "true";

    private final Set<String> registered = new HashSet<>();
    private final Set<String> ruins = new HashSet<>();
    private final Set<String> headquarters = new HashSet<>();
    private final Map<Integer, Territory> territories = new HashMap<>();
    private String planned;
    private String running;
    private boolean begun;
    private int begins;
    private int ends;
    private String violation;

    Commit accept(Commit commit) {
        final String runningBefore = running;
        final Set<String> ruinsBefore = Set.copyOf(ruins);
        final Set<String> headquartersBefore = Set.copyOf(headquarters);
        final Map<Integer, Territory> before = Map.copyOf(territories);
        commit.changes().forEach(this::apply);
        if (violation != null) {
            return commit;
        }

        if (runningBefore == null && running != null) {
            begun = true;
            begins++;
            if (begins > 1) {
                broken(commit, "the war has begun again");
            } else if (territories.values().stream().anyMatch(territory -> !territory.isUntouched())) {
                broken(commit, "a war that begins with " + territories);
            }
        } else if (runningBefore != null && running == null) {
            ends++;
            if (planned == null) {
                broken(commit, "an end that plans no war");
            } else if (!registered.isEmpty() || !ruins.isEmpty() || !headquarters.isEmpty()) {
                broken(commit, "an end that leaves %s, %s, %s".formatted(registered, ruins, headquarters));
            }
        } else if (running != null) {
            if (!ruins.containsAll(ruinsBefore)) {
                broken(commit, "what had fallen stands again: %s became %s".formatted(ruinsBefore, ruins));
            }
            // Nobody in the test fells one.
            if (!headquarters.containsAll(headquartersBefore)) {
                broken(
                        commit,
                        "headquarters are gone before the end: %s became %s"
                                .formatted(headquartersBefore, headquarters));
            }
            before.forEach((id, territory) -> {
                if (territories.get(id).isLessThan(territory)) {
                    broken(commit, "territory %d: %s became %s".formatted(id, territory, territories.get(id)));
                }
            });
        }
        return commit;
    }

    boolean hasBegun() {
        return begun;
    }

    int ends() {
        return ends;
    }

    Set<String> ruins() {
        return Set.copyOf(ruins);
    }

    int headquarters() {
        return headquarters.size();
    }

    /** Whether the catapult of the territory has fallen in the last war. */
    boolean isWithoutCatapult(int territory) {
        return territories.containsKey(territory) && territories.get(territory).catapultDestroyed();
    }

    int npcKills(int territory) {
        return territories.containsKey(territory) ? territories.get(territory).npcKills() : 0;
    }

    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    /** The first one is told. */
    private void broken(Commit commit, String law) {
        if (violation == null) {
            violation = "Commit %d (transaction %d): %s%n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            law,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case WARS -> war(row, gone);
            case STATES -> {
                if (!gone) {
                    territories.put(
                            Integer.parseInt(row.get("territory_id")),
                            new Territory(
                                    Integer.parseInt(row.get("npc_kill_count")),
                                    Integer.parseInt(row.get("captured_ward_count")),
                                    TRUE.equals(row.get("catapult_destroyed")),
                                    numbersOf(row.get("fallen_npcs"))));
                }
            }
            case REGISTERED -> put(registered, row.get("castle_id") + " " + row.get("registrant_id"), gone);
            case RUINS -> put(ruins, row.get("door_id"), gone);
            case HEADQUARTERS -> put(headquarters, row.get("clan_id") + " " + row.get("outpost"), gone);
            default -> {}
        }
    }

    /** Its hour may be moved in the database while no server runs: then the row names another one. */
    private void war(Map<String, String> row, boolean gone) {
        final String at = row.get("begins_at");
        if (gone) {
            planned = at.equals(planned) ? null : planned;
            return;
        }
        switch (row.get("course")) {
            case "PLANNED" -> planned = at;
            case "UNDER_WAY" -> {
                running = at;
                planned = at.equals(planned) ? null : planned;
            }
            case "OVER" -> running = null;
            default -> throw new IllegalArgumentException("Unknown course of a war: " + row);
        }
    }

    /** @param array as PostgreSQL writes one */
    private static Set<String> numbersOf(String array) {
        final String numbers = array.substring(1, array.length() - 1);
        return numbers.isEmpty() ? Set.of() : Set.of(numbers.split(","));
    }

    private static void put(Set<String> rows, String key, boolean gone) {
        if (gone) {
            rows.remove(key);
        } else {
            rows.add(key);
        }
    }

    private record Territory(int npcKills, int wards, boolean catapultDestroyed, Set<String> fallenNpcs) {
        boolean isUntouched() {
            return npcKills == 0 && wards == 0 && !catapultDestroyed && fallenNpcs.isEmpty();
        }

        boolean isLessThan(Territory before) {
            return npcKills < before.npcKills
                    || wards < before.wards
                    || (before.catapultDestroyed && !catapultDestroyed)
                    || !fallenNpcs.containsAll(before.fallenNpcs);
        }
    }
}
