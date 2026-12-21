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

import app.l2nx.highfive.data.holders.ArmorSet;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * Loads armor set bonuses.
 * @author godson, Luno, UnAfraid
 */
@Slf4j
public class ArmorSetData implements IXmlReader {
    private ArmorSet[] armorSets;
    private Map<Integer, ArmorSet> loadingArmorSets;

    /**
     * Instantiates a new armor sets data.
     */
    protected ArmorSetData() {
        load();
    }

    @Override
    public void load() {
        loadingArmorSets = new HashMap<>();
        parseDatapackDirectory("data/stats/armorsets", false);

        final ArmorSet[] sets = new ArmorSet[Collections.max(loadingArmorSets.keySet()) + 1];
        for (Entry<Integer, ArmorSet> armorSet : loadingArmorSets.entrySet()) {
            sets[armorSet.getKey()] = armorSet.getValue();
        }

        armorSets = sets;
        log.info("Loaded {} armor sets.", loadingArmorSets.size());
        loadingArmorSets = null;
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("set".equalsIgnoreCase(d.getNodeName())) {
                        final ArmorSet set = new ArmorSet();
                        for (Node a = d.getFirstChild(); a != null; a = a.getNextSibling()) {
                            final NamedNodeMap attrs = a.getAttributes();
                            switch (a.getNodeName()) {
                                case "chest": {
                                    set.addChest(parseInteger(attrs, "id"));
                                    break;
                                }
                                case "feet": {
                                    set.addFeet(parseInteger(attrs, "id"));
                                    break;
                                }
                                case "gloves": {
                                    set.addGloves(parseInteger(attrs, "id"));
                                    break;
                                }
                                case "head": {
                                    set.addHead(parseInteger(attrs, "id"));
                                    break;
                                }
                                case "legs": {
                                    set.addLegs(parseInteger(attrs, "id"));
                                    break;
                                }
                                case "shield": {
                                    set.addShield(parseInteger(attrs, "id"));
                                    break;
                                }
                                case "skill": {
                                    final int skillId = parseInteger(attrs, "id");
                                    final int skillLevel = parseInteger(attrs, "level");
                                    set.addSkill(new SkillHolder(skillId, skillLevel));
                                    break;
                                }
                                case "shield_skill": {
                                    final int skillId = parseInteger(attrs, "id");
                                    final int skillLevel = parseInteger(attrs, "level");
                                    set.addShieldSkill(new SkillHolder(skillId, skillLevel));
                                    break;
                                }
                                case "enchant6skill": {
                                    final int skillId = parseInteger(attrs, "id");
                                    final int skillLevel = parseInteger(attrs, "level");
                                    set.addEnchant6Skill(new SkillHolder(skillId, skillLevel));
                                    break;
                                }
                                case "con": {
                                    set.addCon(parseInteger(attrs, "val"));
                                    break;
                                }
                                case "dex": {
                                    set.addDex(parseInteger(attrs, "val"));
                                    break;
                                }
                                case "str": {
                                    set.addStr(parseInteger(attrs, "val"));
                                    break;
                                }
                                case "men": {
                                    set.addMen(parseInteger(attrs, "val"));
                                    break;
                                }
                                case "wit": {
                                    set.addWit(parseInteger(attrs, "val"));
                                    break;
                                }
                                case "int": {
                                    set.addInt(parseInteger(attrs, "val"));
                                    break;
                                }
                            }
                        }

                        loadingArmorSets.put(set.getChestId(), set);
                    }
                }
            }
        }
    }

    /**
     * Checks if is armor set.
     * @param chestId the chest Id to verify.
     * @return {@code true} if the chest Id belongs to a registered armor set, {@code false} otherwise.
     */
    public boolean isArmorSet(int chestId) {
        return (armorSets.length > chestId) && (armorSets[chestId] != null);
    }

    /**
     * Gets the sets the.
     * @param chestId the chest Id identifying the armor set.
     * @return the armor set associated to the give chest Id.
     */
    public ArmorSet getSet(int chestId) {
        if (armorSets.length > chestId) {
            return armorSets[chestId];
        }

        return null;
    }

    /**
     * Gets the single instance of ArmorSetsData.
     * @return single instance of ArmorSetsData
     */
    public static ArmorSetData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ArmorSetData INSTANCE = new ArmorSetData();
    }
}
