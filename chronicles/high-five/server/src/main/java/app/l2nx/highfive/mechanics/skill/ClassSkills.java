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

import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.FreeMountsConfig;
import app.l2nx.highfive.config.custom.RebirthConfig;
import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.RebirthManager;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import lombok.extern.slf4j.Slf4j;

/** What a class gives by itself and what the level takes back. */
@Slf4j
public final class ClassSkills {
    // A learned skill stays until the level is this far below the one it is learned at.
    private static final int LEVELS_BELOW = 9;

    private ClassSkills() {}

    /** After a login, a new level or a change of class. */
    public static void grant(Player player) {
        if (PlayerConfig.AUTO_LEARN_SKILLS) {
            learnAll(player, PlayerConfig.AUTO_LEARN_FS_SKILLS, true, PlayerConfig.AUTO_LEARN_SKILLS_WITHOUT_ITEMS);
        } else {
            learnAutomatic(player);
        }

        if (PlayerConfig.DECREASE_SKILL_LEVEL && !player.isGM()) {
            lower(player);
        }

        final List<Skill> freeMounts = new ArrayList<>(0);
        if (FreeMountsConfig.ENABLE_FREE_STRIDER) {
            freeMounts.add(SkillData.getInstance().getSkill(49991, 1));
        }
        if (FreeMountsConfig.ENABLE_FREE_WYVERN) {
            freeMounts.add(SkillData.getInstance().getSkill(49992, 1));
        }
        Skills.grant(player, SkillSource.FREE_MOUNTS, freeMounts);

        if (RebirthConfig.REBIRTH_ALLOW_REBIRTH) {
            RebirthManager.getInstance().grantRebirthSkills(player);
        }

        player.checkItemRestriction();
        SkillList.showSoon(player);
    }

    /** What depends on the class in play beside the learned skills. */
    public static void regiveTemporary(Player player) {
        if (player.isHero()) {
            player.setHero(true);
        }

        if (player.getClan() != null) {
            // The change of a class ends what is held back below zero reputation too.
            ClanSkillGrants.give(player);
        }

        if (RebirthConfig.REBIRTH_ALLOW_REBIRTH) {
            RebirthManager.getInstance().grantRebirthSkills(player);
        }

        player.getInventory().wearAnew();
    }

    /** @return how many skills are new, higher levels of known ones not counted */
    public static int learnAll(
            Player player, boolean includeByFs, boolean includeAutoGet, boolean includeRequiredItems) {
        int skillCounter = 0;

        final Collection<Skill> skills = SkillTreeData.getInstance()
                .getAllAvailableSkills(
                        player, player.getPlayerClass(), includeByFs, includeAutoGet, includeRequiredItems);
        final List<Skill> learned = new ArrayList<>();
        for (Skill skill : skills) {
            final int learnedLevel = Skills.levelFrom(player, SkillSource.LEARNED, skill.getId());
            if (learnedLevel == skill.getLevel()) {
                continue;
            }

            if (learnedLevel == 0) {
                skillCounter++;
            }

            if (skill.isToggle() && player.isAffectedBySkill(skill.getId())) {
                player.stopSkillEffects(SkillFinishType.REMOVED, skill.getId());
            }

            learned.add(skill);

            if (PlayerConfig.AUTO_LEARN_SKILLS) {
                Shortcuts.changeSkillLevel(player, skill.getId(), skill.getLevel());
            }
        }

        LearnedSkills.learn(player, PlayerClasses.of(player).getIndex(), learned);

        if (PlayerConfig.AUTO_LEARN_SKILLS && (skillCounter > 0)) {
            Shortcuts.show(player);
            player.tell(ServerTextShown.builder(ServerText.NEW_SKILLS_LEARNED)
                    .number(skillCounter)
                    .build());
        }

        return skillCounter;
    }

    private static void learnAutomatic(Player player) {
        final List<SkillLearn> autoGetSkills = SkillTreeData.getInstance().getAvailableAutoGetSkills(player);
        final SkillData st = SkillData.getInstance();
        Skill skill;
        for (SkillLearn s : autoGetSkills) {
            skill = st.getSkill(s.getSkillId(), s.getSkillLevel());
            if (skill != null) {
                LearnedSkills.learn(player, skill);
            } else {
                log.warn("Skipping null auto-get skill for {}", player);
            }
        }
    }

    /**
     * Lowers a skill to the next possible level once the level of the player falls too far below the one it needs. An enchanted
     * one is judged as its last normal step, and the enchantment goes whole.
     */
    public static void lower(Player player) {
        for (Entry<Integer, Skill> e : Skills.from(player, SkillSource.LEARNED).entrySet()) {
            final int step = e.getValue().getLevel() < 100
                    ? e.getValue().getLevel()
                    : EnchantSkillGroupsData.getInstance()
                            .getSkillEnchantmentBySkillId(e.getKey())
                            .getBaseLevel();
            final SkillLearn learn =
                    SkillTreeData.getInstance().getClassSkill(e.getKey(), step, player.getPlayerClass());
            if (learn != null) {
                final int levelDiff = e.getKey() == CommonSkill.EXPERTISE.getId() ? 0 : LEVELS_BELOW;
                if (player.getLevel() < (learn.getGetLevel() - levelDiff)) {
                    lower(player, e.getValue(), levelDiff);
                }
            }
        }
    }

    private static void lower(Player player, Skill skill, int levelDiff) {
        int nextLevel = -1;
        final Map<Integer, SkillLearn> skillTree =
                SkillTreeData.getInstance().getCompleteClassSkillTree(player.getPlayerClass());
        for (SkillLearn sl : skillTree.values()) {
            if ((sl.getSkillId() == skill.getId())
                    && (nextLevel < sl.getSkillLevel())
                    && (player.getLevel() >= (sl.getGetLevel() - levelDiff))) {
                nextLevel = sl.getSkillLevel();
            }
        }

        if (nextLevel == -1) {
            log.info("Removing skill {} from {}", skill, player);
            LearnedSkills.forget(player, skill.getId());
        } else {
            log.info("Decreasing skill {} to {} for {}", skill, nextLevel, player);
            LearnedSkills.learn(player, SkillData.getInstance().getSkill(skill.getId(), nextLevel));
        }
    }
}
