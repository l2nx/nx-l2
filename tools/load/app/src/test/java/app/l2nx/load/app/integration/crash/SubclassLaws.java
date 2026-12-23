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
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * What must hold after every commit for a character who only changes its classes: whatever is stored for a class index is
 * of the class at that index. A class saved without its skills, shortcuts or items breaks it, and so do those saved without
 * their class.
 */
final class SubclassLaws {
    /** The class that is given an item to learn skills of others with, and a note that it was given. */
    static final int CARDINAL = 97;

    static final int POMANDER = 15_307;
    static final String POMANDER_GIVEN = "HOLY_POMANDER_" + CARDINAL;

    private static final String CHARACTERS = "game.characters";
    private static final String SUBCLASSES = "game.character_subclasses";
    private static final String SKILLS = "game.character_skills";
    private static final String SHORTCUTS = "game.character_shortcuts";
    private static final String VARIABLES = "game.character_variables";
    private static final String ITEMS = "game.items";

    private final String name;
    private final ClassTrees trees;
    /** Class ids by class index; the base class has the index 0. */
    private final Map<Integer, Integer> classes = new TreeMap<>();

    private final Map<Integer, Set<Integer>> skills = new HashMap<>();
    /** The class a shortcut names, by class index and place. */
    private final Map<Integer, Map<String, Integer>> shortcuts = new HashMap<>();
    /** Class indexes that have got another class since the beginning. */
    private final Set<Integer> changed = new HashSet<>();

    private final Set<String> pomanders = new HashSet<>();
    private boolean pomanderGiven;
    private String character;
    private int playing;
    private String progress;
    private String begun;
    private String violation;

    SubclassLaws(String name, ClassTrees trees) {
        this.name = name;
        this.trees = trees;
    }

    void accept(Commit commit) {
        commit.changes().forEach(this::apply);
        if (commit.marks().contains(StreamMark.CLASSES_STORED)) {
            begun = progress;
            changed.clear();
        }
        if (begun == null || violation != null) {
            return;
        }
        final List<String> broken = broken();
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
        return begun != null;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private List<String> broken() {
        final List<String> broken = new ArrayList<>();
        if (!classes.containsValue(playing)) {
            broken.add("plays the class %d and has %s".formatted(playing, classes));
        }
        if (!begun.equals(progress)) {
            broken.add("the base class had %s and has %s".formatted(begun, progress));
        }
        skills.forEach((index, known) -> known.stream()
                .filter(skill -> !classes.containsKey(index) || !trees.has(classes.get(index), skill))
                .forEach(skill -> broken.add(
                        "the skill %d at the index %d of the class %s".formatted(skill, index, classes.get(index)))));
        shortcuts.forEach((index, placed) -> placed.values().stream()
                .filter(named -> !named.equals(classes.get(index)))
                .forEach(named -> broken.add("the shortcut of the class %d at the index %d of the class %s"
                        .formatted(named, index, classes.get(index)))));
        changed.stream()
                .filter(index -> skills.getOrDefault(index, Set.of()).isEmpty())
                .forEach(index -> broken.add("the new class %d has no skills".formatted(classes.get(index))));
        final boolean cardinal = classes.containsValue(CARDINAL);
        if (cardinal == pomanders.isEmpty() || cardinal != pomanderGiven) {
            broken.add("a cardinal: %s, its items: %s, noted as given: %s"
                    .formatted(cardinal, pomanders.size(), pomanderGiven));
        }
        return broken;
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        if (change.table().equals(CHARACTERS)) {
            if (!gone && row.get("name").equals(name)) {
                character = row.get("id");
                playing = number(row, "class_id");
                classes.put(0, number(row, "base_class_id"));
                progress =
                        "level %s, exp %s, SP %s".formatted(row.get("character_level"), row.get("exp"), row.get("sp"));
            }
            return;
        }
        if (change.table().equals(ITEMS)) {
            if (!gone
                    && character != null
                    && character.equals(row.get("owner_id"))
                    && number(row, "item_template_id") == POMANDER) {
                pomanders.add(row.get("id"));
            } else {
                pomanders.remove(row.get("id"));
            }
            return;
        }
        if (character == null || !character.equals(row.get("character_id"))) {
            return;
        }
        switch (change.table()) {
            case SUBCLASSES -> {
                final int index = number(row, "class_index");
                if (gone) {
                    classes.remove(index);
                    changed.remove(index);
                } else {
                    final int classId = number(row, "class_id");
                    final Integer before = classes.put(index, classId);
                    if (before == null || before != classId) {
                        changed.add(index);
                    }
                }
            }
            case SKILLS -> {
                final Set<Integer> known = skills.computeIfAbsent(number(row, "class_index"), _ -> new HashSet<>());
                if (gone) {
                    known.remove(number(row, "skill_id"));
                } else {
                    known.add(number(row, "skill_id"));
                }
            }
            case SHORTCUTS -> {
                final Map<String, Integer> placed =
                        shortcuts.computeIfAbsent(number(row, "class_index"), _ -> new HashMap<>());
                final String place = row.get("page") + "/" + row.get("slot");
                if (gone) {
                    placed.remove(place);
                } else {
                    placed.put(place, number(row, "target_id"));
                }
            }
            case VARIABLES -> {
                if (row.get("name").equals(POMANDER_GIVEN)) {
                    pomanderGiven = !gone;
                }
            }
            default -> {}
        }
    }

    private static int number(Map<String, String> row, String column) {
        return Integer.parseInt(row.get(column));
    }
}
