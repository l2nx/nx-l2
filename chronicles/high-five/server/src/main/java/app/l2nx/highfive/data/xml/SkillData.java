/*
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
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.util.DocumentSkill;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.stereotype.Component;

/**
 * The {@code SkillData} class is responsible for parsing, loading, and managing skill data within the game server.
 */
@Slf4j
@Component
public class SkillData {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static SkillData instance;

    private Map<Integer, Skill> skillsByHash;
    private Map<Integer, Integer> maxSkillLevels;
    private Set<Integer> enchantable;

    public SkillData() {
        instance = this;
    }

    private void processDirectory(String dirName, List<File> list) {
        final File dir = new File(ServerConfig.DATAPACK_ROOT, dirName);
        final File[] files = dir.listFiles();
        if (files == null) {
            throw new IllegalArgumentException(dir.getPath() + " is no folder that can be read");
        }

        for (File file : files) {
            if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".xml")) {
                list.add(file);
            }
        }
    }

    public void load() {
        final Map<Integer, Skill> loadedSkills = new HashMap<>();
        EnchantSkillGroupsData.getInstance().loadRoutes(() -> loadAllSkills(loadedSkills));

        final Map<Integer, Integer> loadedMaxLevels = new HashMap<>();
        final Set<Integer> loadedEnchantable = new HashSet<>();
        for (Skill skill : loadedSkills.values()) {
            final int skillId = skill.getId();
            final int skillLevel = skill.getLevel();
            if (skillLevel > 99) {
                loadedEnchantable.add(skillId);
                continue;
            }

            // Only non-enchanted skills.
            if (skillLevel > loadedMaxLevels.getOrDefault(skillId, 0)) {
                loadedMaxLevels.put(skillId, skillLevel);
            }
        }

        skillsByHash = Map.copyOf(loadedSkills);
        maxSkillLevels = Map.copyOf(loadedMaxLevels);
        enchantable = Set.copyOf(loadedEnchantable);
    }

    private void loadAllSkills(Map<Integer, Skill> allSkills) {
        final List<File> skillFiles = new ArrayList<>();
        processDirectory("data/stats/skills", skillFiles);
        // The skills of an operator, who may have none.
        if (GameSettings.DATAPACK.get().custom().skills()
                && new File(ServerConfig.DATAPACK_ROOT, "data/stats/skills/custom").isDirectory()) {
            processDirectory("data/stats/skills/custom", skillFiles);
        }

        final IdFiles ids = new IdFiles();
        final List<Skill> loaded = new ArrayList<>();
        IXmlReader.parseAll(
                skillFiles,
                // Building the skills registers enchant routes: only the XML may be read on the parse pool.
                IXmlReader::parseXml,
                (file, document) -> {
                    final DocumentSkill skills = new DocumentSkill(file);
                    skills.parse(document);
                    for (Skill skill : skills.getSkills()) {
                        // Every skill has a first level, and one file holds all of its levels.
                        if ((skill.getLevel() == 1) && ids.addOrReplace(skill.getId(), file)) {
                            loaded.removeIf(replaced -> replaced.getId() == skill.getId());
                        }
                        loaded.add(skill);
                    }
                });
        for (Skill skill : loaded) {
            allSkills.put(SkillData.getSkillHashCode(skill), skill);
        }

        log.info("Loaded {} Skill templates from XML files.", loaded.size());
    }

    /**
     * Generates a unique hash code for a skill based on its ID and level.
     * @param skill The {@link Skill} instance to be hashed.
     * @return A unique hash code combining skill ID and level.
     */
    public static int getSkillHashCode(Skill skill) {
        return getSkillHashCode(skill.getId(), skill.getLevel());
    }

    /**
     * Generates a unique hash code for a skill based on its ID and level.
     * @param skillId The ID of the skill.
     * @param skillLevel The level of the skill.
     * @return A unique hash code combining skill ID and level.
     */
    public static int getSkillHashCode(int skillId, int skillLevel) {
        return (skillId * 1021) + skillLevel;
    }

    /**
     * Retrieves a skill based on its ID and level.
     * @param skillId The ID of the skill.
     * @param level The level of the skill.
     * @return The {@link Skill} object if found, or null if not found.
     */
    public Skill getSkill(int skillId, int level) {
        final Skill result = skillsByHash.get(getSkillHashCode(skillId, level));
        if (result != null) {
            return result;
        }

        // Skill/level not found, fix for transformation scripts.
        final int maxLevel = getMaxLevel(skillId);

        // Requested level too high.
        if ((maxLevel > 0) && (level > maxLevel)) {
            log.warn(
                    "Call to unexisting skill level id: {} requested level: {} max level: {}.{}{}",
                    skillId,
                    level,
                    maxLevel,
                    System.lineSeparator(),
                    ExceptionUtils.getStackTrace(new Exception()));
            return skillsByHash.get(getSkillHashCode(skillId, maxLevel));
        }

        log.warn(
                "No skill info found for skill id {} and skill level {}.{}{}",
                skillId,
                level,
                System.lineSeparator(),
                ExceptionUtils.getStackTrace(new Exception()));
        return null;
    }

    /**
     * Retrieves the maximum level available for a skill based on its ID.
     * @param skillId The ID of the skill.
     * @return The maximum level for the specified skill ID, or 0 if the skill ID is not found.
     */
    public int getMaxLevel(int skillId) {
        final Integer maxLevel = maxSkillLevels.get(skillId);
        return maxLevel != null ? maxLevel : 0;
    }

    /**
     * Verifies if the given skill ID correspond to an enchantable skill.
     * @param skillId the skill ID
     * @return {@code true} if the skill is enchantable, {@code false} otherwise
     */
    public boolean isEnchantable(int skillId) {
        return enchantable.contains(skillId);
    }

    /**
     * Retrieves an array of siege-related skills based on certain conditions.
     * <p>
     * If {@code addNoble} is true, the list will include the Advanced Headquarters skill. If {@code hasCastle} is true, additional castle-specific skills such as Outpost Construction and Outpost Demolition are added.
     * </p>
     * @param addNoble Whether to include Advanced Headquarters skill.
     * @param hasCastle Whether to include castle-related skills.
     * @return A {@link List} of siege-related {@link Skill} objects.
     */
    public Skill[] getSiegeSkills(boolean addNoble, boolean hasCastle) {
        final Skill[] result = new Skill[2 + (addNoble ? 1 : 0) + (hasCastle ? 2 : 0)];
        int i = 0;
        result[i++] = skillsByHash.get(getSkillHashCode(246, 1));
        result[i++] = skillsByHash.get(getSkillHashCode(247, 1));
        if (addNoble) {
            result[i++] = skillsByHash.get(getSkillHashCode(326, 1));
        }

        if (hasCastle) {
            result[i++] = skillsByHash.get(getSkillHashCode(844, 1));
            result[i++] = skillsByHash.get(getSkillHashCode(845, 1));
        }

        return result;
    }

    public static SkillData getInstance() {
        final SkillData current = instance;
        if (current == null) {
            throw new IllegalStateException("SkillData is used before the Spring context created it.");
        }

        return current;
    }
}
