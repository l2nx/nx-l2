/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The skills a player learned in each class, as they are stored. */
public final class LearnedSkills {
    private static final ComponentKey<Learned> KEY = ComponentKey.of(Learned.class);

    private LearnedSkills() {}

    /**
     * A change replaces the whole value and never touches the one before, so the save knows by the instance that nothing
     * changed.
     *
     * @param byClass by class index the levels by skill id, in the order learned
     */
    private record Learned(Map<Integer, Map<Integer, Integer>> byClass) {
        private static final Learned NONE = new Learned(Map.of());

        private Map<Integer, Integer> levels(int classIndex) {
            return byClass.getOrDefault(classIndex, Map.of());
        }
    }

    public static void load(Player player, Map<Integer, List<CharacterSkill>> stored) {
        final Map<Integer, Map<Integer, Integer>> byClass = new HashMap<>();
        stored.forEach((classIndex, rows) -> {
            final Map<Integer, Integer> levels = new LinkedHashMap<>();
            rows.forEach(row -> levels.put(row.id().skillId(), row.skillLevel()));
            byClass.put(classIndex, levels);
        });
        KEY.attach(player, new Learned(byClass));
    }

    /** By skill id, read-only. */
    public static Map<Integer, Integer> levels(Player player, int classIndex) {
        return Collections.unmodifiableMap(learned(player).levels(classIndex));
    }

    public static void learn(Player player, int classIndex, Collection<Skill> skills) {
        change(player, classIndex, levels -> skills.forEach(skill -> levels.put(skill.getId(), skill.getLevel())));
    }

    public static void forget(Player player, int classIndex, int skillId) {
        // Most skills taken away were given for a time and never learned: Seven Signs takes one from everybody at once.
        if (learned(player).levels(classIndex).containsKey(skillId)) {
            change(player, classIndex, levels -> levels.remove(skillId));
        }
    }

    public static void forgetClass(Player player, int classIndex) {
        change(player, classIndex, Map::clear);
    }

    private static void change(Player player, int classIndex, Consumer<Map<Integer, Integer>> change) {
        final Learned before = learned(player);
        final Map<Integer, Integer> levels = new LinkedHashMap<>(before.levels(classIndex));
        change.accept(levels);
        if (levels.equals(before.levels(classIndex))) {
            return;
        }

        final Map<Integer, Map<Integer, Integer>> byClass = new HashMap<>(before.byClass());
        byClass.put(classIndex, levels);
        KEY.attach(player, new Learned(byClass));
    }

    // A character that is being created is asked for its skills before it has any.
    private static Learned learned(Player player) {
        final Learned learned = KEY.get(player);
        return learned == null ? Learned.NONE : learned;
    }

    /** The same instance as long as nothing changes. */
    public static Object state(Player player) {
        return KEY.get(player);
    }

    /** Fails for a player that was never loaded: taken for one without skills, its save would delete the rows. */
    public static List<CharacterSkill> rows(Player player) {
        final List<CharacterSkill> rows = new ArrayList<>();
        KEY.get(player)
                .byClass()
                .forEach((classIndex, levels) -> levels.forEach((skillId, level) -> rows.add(CharacterSkill.builder()
                        .id(CharacterSkill.Key.builder()
                                .characterId(player.getCharacterId())
                                .classIndex(classIndex)
                                .skillId(skillId)
                                .build())
                        .skillLevel(level)
                        .build())));
        return rows;
    }
}
