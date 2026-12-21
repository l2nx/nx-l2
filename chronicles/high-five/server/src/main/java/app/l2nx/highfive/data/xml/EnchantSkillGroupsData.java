/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillGroup;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillGroup.EnchantSkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillLearn;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * This class holds the Enchant Groups information.
 * @author Micr0
 */
@Slf4j
public class EnchantSkillGroupsData implements IXmlReader {
    public static final int NORMAL_ENCHANT_COST_MULTIPLIER = GeneralConfig.NORMAL_ENCHANT_COST_MULTIPLIER;
    public static final int SAFE_ENCHANT_COST_MULTIPLIER = GeneralConfig.SAFE_ENCHANT_COST_MULTIPLIER;

    public static final int NORMAL_ENCHANT_BOOK = 6622;
    public static final int SAFE_ENCHANT_BOOK = 9627;
    public static final int CHANGE_ENCHANT_BOOK = 9626;
    public static final int UNTRAIN_ENCHANT_BOOK = 9625;

    private Map<Integer, EnchantSkillGroup> enchantSkillGroups = Map.of();
    private Map<Integer, EnchantSkillGroup> loadingEnchantSkillGroups;

    private Map<Integer, EnchantSkillLearn> enchantSkillTrees = Map.of();
    private Map<Integer, EnchantSkillLearn> loadingEnchantSkillTrees;

    /**
     * Instantiates a new enchant groups table.
     */
    protected EnchantSkillGroupsData() {
        load();
    }

    @Override
    public void load() {
        loadingEnchantSkillGroups = new HashMap<>();
        parseDatapackFile("data/EnchantSkillGroups.xml");
        enchantSkillGroups = Map.copyOf(loadingEnchantSkillGroups);
        loadingEnchantSkillGroups = null;
        int routes = 0;
        for (EnchantSkillGroup group : enchantSkillGroups.values()) {
            routes += group.getEnchantGroupDetails().size();
        }

        log.info("Loaded {} groups and {} routes.", enchantSkillGroups.size(), routes);
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("group".equalsIgnoreCase(d.getNodeName())) {
                        NamedNodeMap attrs = d.getAttributes();
                        final int id = parseInteger(attrs, "id");
                        EnchantSkillGroup group = loadingEnchantSkillGroups.get(id);
                        if (group == null) {
                            group = new EnchantSkillGroup(id);
                            loadingEnchantSkillGroups.put(id, group);
                        }

                        for (Node b = d.getFirstChild(); b != null; b = b.getNextSibling()) {
                            if ("enchant".equalsIgnoreCase(b.getNodeName())) {
                                attrs = b.getAttributes();
                                final StatSet set = new StatSet();
                                for (int i = 0; i < attrs.getLength(); i++) {
                                    final Node att = attrs.item(i);
                                    set.set(att.getNodeName(), att.getNodeValue());
                                }

                                group.addEnchantDetail(new EnchantSkillHolder(set));
                            }
                        }
                    }
                }
            }
        }
    }

    public void loadRoutes(Runnable skillLoad) {
        loadingEnchantSkillTrees = new HashMap<>();
        skillLoad.run();
        enchantSkillTrees = Map.copyOf(loadingEnchantSkillTrees);
        loadingEnchantSkillTrees = null;
    }

    /**
     * Adds the new route for skill.
     * @param skillId the skill id
     * @param maxLvL the max level
     * @param route the route
     * @param group the group
     * @return the int
     */
    public int addNewRouteForSkill(int skillId, int maxLvL, int route, int group) {
        EnchantSkillLearn enchantableSkill = loadingEnchantSkillTrees.get(skillId);
        if (enchantableSkill == null) {
            enchantableSkill = new EnchantSkillLearn(skillId, maxLvL);
            loadingEnchantSkillTrees.put(skillId, enchantableSkill);
        }

        final EnchantSkillGroup groupData = enchantSkillGroups.get(group);
        if (groupData != null) {
            enchantableSkill.addNewEnchantRoute(route, group);
            return groupData.getEnchantGroupDetails().size();
        }

        log.error(
                "Error while loading generating enchant skill id: {}; route: {}; missing group: {}",
                skillId,
                route,
                group);
        return 0;
    }

    /**
     * Gets the skill enchantment for skill.
     * @param skill the skill
     * @return the skill enchantment for skill
     */
    public EnchantSkillLearn getSkillEnchantmentForSkill(Skill skill) {
        // There is enchantment for this skill and we have the required level of it.
        final EnchantSkillLearn esl = getSkillEnchantmentBySkillId(skill.getId());
        return (esl != null) && (skill.getLevel() >= esl.getBaseLevel()) ? esl : null;
    }

    /**
     * Gets the skill enchantment by skill id.
     * @param skillId the skill id
     * @return the skill enchantment by skill id
     */
    public EnchantSkillLearn getSkillEnchantmentBySkillId(int skillId) {
        return enchantSkillTrees.get(skillId);
    }

    /**
     * Gets the enchant skill group by id.
     * @param id the id
     * @return the enchant skill group by id
     */
    public EnchantSkillGroup getEnchantSkillGroupById(int id) {
        return enchantSkillGroups.get(id);
    }

    /**
     * Gets the enchant skill sp cost.
     * @param skill the skill
     * @return the enchant skill sp cost
     */
    public int getEnchantSkillSpCost(Skill skill) {
        final EnchantSkillLearn enchantSkillLearn = enchantSkillTrees.get(skill.getId());
        if (enchantSkillLearn != null) {
            final EnchantSkillHolder esh = enchantSkillLearn.getEnchantSkillHolder(skill.getLevel());
            if (esh != null) {
                return esh.getSpCost();
            }
        }

        return Integer.MAX_VALUE;
    }

    /**
     * Gets the enchant skill Adena cost.
     * @param skill the skill
     * @return the enchant skill Adena cost
     */
    public int getEnchantSkillAdenaCost(Skill skill) {
        final EnchantSkillLearn enchantSkillLearn = enchantSkillTrees.get(skill.getId());
        if (enchantSkillLearn != null) {
            final EnchantSkillHolder esh = enchantSkillLearn.getEnchantSkillHolder(skill.getLevel());
            if (esh != null) {
                return esh.getAdenaCost();
            }
        }

        return Integer.MAX_VALUE;
    }

    /**
     * Gets the enchant skill rate.
     * @param player the player
     * @param skill the skill
     * @return the enchant skill rate
     */
    public byte getEnchantSkillRate(Player player, Skill skill) {
        final EnchantSkillLearn enchantSkillLearn = enchantSkillTrees.get(skill.getId());
        if (enchantSkillLearn != null) {
            final EnchantSkillHolder esh = enchantSkillLearn.getEnchantSkillHolder(skill.getLevel());
            if (esh != null) {
                return esh.getRate(player);
            }
        }

        return 0;
    }

    /**
     * Gets the single instance of EnchantGroupsData.
     * @return single instance of EnchantGroupsData
     */
    public static EnchantSkillGroupsData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final EnchantSkillGroupsData INSTANCE = new EnchantSkillGroupsData();
    }
}
