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
 * What a death takes, it takes in one commit, and what has fallen is still there. The laws hold for one who has karma at each
 * death, always loses one thing by it, kills nobody, gives nothing away and is brought back by the game master with all of
 * its experience, and who dies at most once in a commit.
 */
final class DeathLaws {
    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";

    private final String name;
    private final String template;
    /** All there are of the things it can lose, wherever they are. */
    private final Set<String> things = new HashSet<>();

    private final Set<String> held = new HashSet<>();
    private int allThings;
    private String character;
    private State now;
    private boolean begun;
    private int deaths;
    private int resurrections;
    private String violation;

    /** @param template of the things it can lose */
    DeathLaws(String name, int template) {
        this.name = name;
        this.template = Integer.toString(template);
    }

    /** @param before the experience a resurrection counts from, 0 for none */
    private record State(long experience, long before, int karma) {}

    void accept(Commit commit) {
        final State earlier = now;
        final Set<String> heldEarlier = Set.copyOf(held);
        commit.changes().forEach(this::apply);
        if (commit.marks().contains(StreamMark.STARTING)) {
            // Until the test has given it all it begins the next round with.
            begun = false;
        }
        if (commit.marks().contains(StreamMark.MORTALS_STORED)) {
            begun = true;
            allThings = things.size();
            return;
        }
        if (!begun || violation != null) {
            return;
        }
        final long lost =
                heldEarlier.stream().filter(thing -> !held.contains(thing)).count();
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
        final boolean raised = earlier.before() > 0 && now.before() == 0;
        // Experience that comes back takes some of the karma too.
        final boolean died = !raised
                && (now.karma() < earlier.karma()
                        || now.experience() < earlier.experience()
                        || now.before() > 0 && now.before() != earlier.before());
        if (died) {
            deaths++;
        }
        if (lost != (died ? 1 : 0)) {
            broken.add("%d things have left the bag of %s, but %s became %s".formatted(lost, name, earlier, now));
        }
        if (died && now.karma() >= earlier.karma()) {
            broken.add("the karma of %s has not fallen by a death, %s became %s".formatted(name, earlier, now));
        }
        if (things.size() != allThings) {
            broken.add("there are %d things, not %d".formatted(things.size(), allThings));
        }
        if (now.before() > 0 && now.experience() >= now.before()) {
            broken.add("%s is dead and has lost no experience, %s became %s".formatted(name, earlier, now));
        }
        if (now.experience() > Math.max(earlier.experience(), earlier.before())) {
            broken.add("%s has got experience from nowhere, %s became %s".formatted(name, earlier, now));
        }
        if (raised) {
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
        if (change.table().equals(CHARACTERS)
                && !gone
                && name.equals(change.columns().get("name"))) {
            character = change.columns().get("id");
            now = new State(
                    Long.parseLong(change.columns().get("exp")),
                    Long.parseLong(change.columns().get("exp_before_death")),
                    Integer.parseInt(change.columns().get("karma")));
        } else if (change.table().equals(ITEMS)) {
            final String thing = change.columns().get("id");
            things.remove(thing);
            held.remove(thing);
            if (!gone && template.equals(change.columns().get("item_template_id"))) {
                things.add(thing);
                if (character != null && character.equals(change.columns().get("owner_id"))) {
                    held.add(thing);
                }
            }
        }
    }
}
