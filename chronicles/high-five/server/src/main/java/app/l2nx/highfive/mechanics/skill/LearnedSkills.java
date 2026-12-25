/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AuditLog;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.SkillCheckSettings;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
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
import lombok.extern.slf4j.Slf4j;

/** The skills a player learned in each class, as they are stored. */
@Slf4j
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
        return Collections.unmodifiableMap(KEY.require(player).levels(classIndex));
    }

    /** Gives the player the skills of the class in play, instead of those of the one before. */
    public static void restore(Player player) {
        final List<Skill> learned = new ArrayList<>();
        for (Map.Entry<Integer, Integer> row :
                levels(player, PlayerClasses.of(player).getIndex()).entrySet()) {
            final int id = row.getKey();
            final int level = row.getValue();

            final Skill skill = SkillData.getInstance().getSkill(id, level);
            if (skill == null) {
                log.warn(
                        "Skipped null skill Id: {} Level: {} while restoring player skills for playerObjId: {}",
                        id,
                        level,
                        player.getObjectId());
                continue;
            }
            final SkillCheckSettings settings = GameSettings.SKILL_CHECK.get();

            if (settings.enabled()
                    && (!player.isGM() || settings.gameMasters())
                    && !SkillTreeData.getInstance().isSkillAllowed(player, skill)) {
                final String found = "Player " + player.getName() + " has invalid skill " + skill.getName() + " ("
                        + skill.getId() + "/" + skill.getLevel() + "), class:"
                        + ClassListData.getInstance()
                                .getClass(player.getPlayerClass())
                                .className();
                AuditLog.found(player, found);
                GmListTable.getInstance().broadcastMessageToGMs(found);
                if (settings.takesAway()) {
                    forget(player, id);
                    continue;
                }
            }
            learned.add(skill);
        }
        Skills.grant(player, SkillSource.LEARNED, learned);
    }

    /** By the class in play. */
    public static void learn(Player player, Skill skill) {
        learn(player, PlayerClasses.of(player).getIndex(), List.of(skill));
    }

    public static void learn(Player player, int classIndex, Collection<Skill> skills) {
        change(player, classIndex, levels -> skills.forEach(skill -> levels.put(skill.getId(), skill.getLevel())));
        if (classIndex == PlayerClasses.of(player).getIndex()) {
            skills.forEach(skill -> Skills.add(player, SkillSource.LEARNED, skill));
        }
    }

    /** By the class in play. */
    public static void forget(Player player, int skillId) {
        if (!KEY.require(player).levels(PlayerClasses.of(player).getIndex()).containsKey(skillId)) {
            return;
        }
        change(player, PlayerClasses.of(player).getIndex(), levels -> levels.remove(skillId));
        Skills.remove(player, SkillSource.LEARNED, skillId);
        if (Skills.known(player, skillId) == null) {
            Shortcuts.forgetInActiveClass(player, ShortcutType.SKILL, skillId);
        }
    }

    public static void forgetClass(Player player, int classIndex) {
        change(player, classIndex, Map::clear);
        if (classIndex == PlayerClasses.of(player).getIndex()) {
            Skills.revoke(player, SkillSource.LEARNED);
        }
    }

    private static void change(Player player, int classIndex, Consumer<Map<Integer, Integer>> change) {
        final Learned before = KEY.require(player);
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
        return new TakenSkills(player.getCharacterId(), KEY.require(player).byClass());
    }

    public static List<CharacterSkill> rows(Player player) {
        return rows(player.getCharacterId(), KEY.require(player).byClass());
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
