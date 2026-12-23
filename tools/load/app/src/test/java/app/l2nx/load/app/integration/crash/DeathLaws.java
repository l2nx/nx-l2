/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a death takes, it takes in one commit. The laws hold for one who has karma at each death, always loses a thing by it,
 * kills nobody, gives nothing away and is brought back by the game master, and who dies at most once in a commit.
 */
final class DeathLaws {
    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";

    private final String name;
    private final Set<String> things = new HashSet<>();
    private String character;
    private State now;
    private boolean begun;
    private int deaths;
    private int resurrections;
    private String violation;

    DeathLaws(String name) {
        this.name = name;
    }

    /** @param before the experience a resurrection counts from, 0 for none */
    private record State(long experience, long before, int karma) {}

    void accept(Commit commit) {
        final State earlier = now;
        final Set<String> held = Set.copyOf(things);
        commit.changes().forEach(this::apply);
        if (commit.marks().contains(StreamMark.MORTALS_STORED)) {
            begun = true;
            return;
        }
        if (!begun || violation != null) {
            return;
        }
        final long lost = held.stream().filter(thing -> !things.contains(thing)).count();
        final List<String> broken = broken(earlier, lost);
        if (!broken.isEmpty()) {
            violation = "Commit %d (transaction %d): %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            String.join("; ", broken),
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    boolean hasBegun() {
        return begun;
    }

    int deaths() {
        return deaths;
    }

    /** Those stored apart from their death. */
    int resurrections() {
        return resurrections;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private List<String> broken(State earlier, long lost) {
        final List<String> broken = new ArrayList<>();
        final boolean died = now.karma() < earlier.karma()
                || now.experience() < earlier.experience()
                || now.before() > 0 && now.before() != earlier.before();
        if (died) {
            deaths++;
        }
        if (died != lost > 0) {
            broken.add("%d things have left the bag of %s, but %s became %s".formatted(lost, name, earlier, now));
        }
        if (died && now.karma() >= earlier.karma()) {
            broken.add("the karma of %s has not fallen by a death, %s became %s".formatted(name, earlier, now));
        }
        if (now.experience() > Math.max(earlier.experience(), earlier.before())) {
            broken.add("%s has got experience from nowhere, %s became %s".formatted(name, earlier, now));
        }
        if (!died && earlier.before() > 0 && now.before() == 0) {
            resurrections++;
            if (now.experience() != earlier.before()) {
                broken.add("a resurrection has not given %s back what the death took, %s became %s"
                        .formatted(name, earlier, now));
            }
        }
        return broken;
    }

    private void apply(RowChange change) {
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        if (change.table().equals(CHARACTERS) && !gone && name.equals(change.columns().get("name"))) {
            character = change.columns().get("id");
            now = new State(
                    Long.parseLong(change.columns().get("exp")),
                    Long.parseLong(change.columns().get("exp_before_death")),
                    Integer.parseInt(change.columns().get("karma")));
        } else if (change.table().equals(ITEMS)) {
            final String thing = change.columns().get("id");
            if (!gone && character != null && character.equals(change.columns().get("owner_id"))) {
                things.add(thing);
            } else {
                things.remove(thing);
            }
        }
    }
}
