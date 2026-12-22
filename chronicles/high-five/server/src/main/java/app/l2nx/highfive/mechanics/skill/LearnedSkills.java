/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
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
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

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
        private Map<Integer, Integer> levels(int classIndex) {
            return byClass.getOrDefault(classIndex, Map.of());
        }
    }

    private record TakenSkills(UUID characterId, Map<Integer, Map<Integer, Integer>> byClass)
            implements Snapshot<CharacterSkill.Key, CharacterSkill> {
        @Override
        public Set<CharacterSkill.Key> keys() {
            return rows(_ -> null).keySet();
        }

        @Override
        public Map<CharacterSkill.Key, CharacterSkill> rows(Function<CharacterSkill.Key, CharacterSkill> saved) {
            return Snapshot.index(LearnedSkills.rows(characterId, byClass), CharacterSkill::id);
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
        return Collections.unmodifiableMap(KEY.get(player).levels(classIndex));
    }

    public static void learn(Player player, int classIndex, Collection<Skill> skills) {
        change(player, classIndex, levels -> skills.forEach(skill -> levels.put(skill.getId(), skill.getLevel())));
    }

    public static void forget(Player player, int classIndex, int skillId) {
        // Most skills taken away were given for a time and never learned: Seven Signs takes one from everybody at once.
        if (KEY.get(player).levels(classIndex).containsKey(skillId)) {
            change(player, classIndex, levels -> levels.remove(skillId));
        }
    }

    public static void forgetClass(Player player, int classIndex) {
        change(player, classIndex, Map::clear);
    }

    private static void change(Player player, int classIndex, Consumer<Map<Integer, Integer>> change) {
        final Learned before = KEY.get(player);
        final Map<Integer, Integer> levels = new LinkedHashMap<>(before.levels(classIndex));
        change.accept(levels);
        if (levels.equals(before.levels(classIndex))) {
            return;
        }

        final Map<Integer, Map<Integer, Integer>> byClass = new HashMap<>(before.byClass());
        byClass.put(classIndex, levels);
        KEY.attach(player, new Learned(byClass));
    }

    /** The same instance as long as nothing changes. */
    public static Object state(Player player) {
        return KEY.get(player);
    }

    /** Fails for a player that was never loaded: taken for one without skills, its save would delete the rows. */
    public static Snapshot<CharacterSkill.Key, CharacterSkill> take(Player player) {
        return new TakenSkills(player.getCharacterId(), KEY.get(player).byClass());
    }

    public static List<CharacterSkill> rows(Player player) {
        return rows(player.getCharacterId(), KEY.get(player).byClass());
    }

    private static List<CharacterSkill> rows(UUID characterId, Map<Integer, Map<Integer, Integer>> byClass) {
        final List<CharacterSkill> rows = new ArrayList<>();
        byClass.forEach((classIndex, levels) -> levels.forEach((skillId, level) -> rows.add(CharacterSkill.builder()
                .id(CharacterSkill.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .skillId(skillId)
                        .build())
                .skillLevel(level)
                .build())));
        return rows;
    }
}
