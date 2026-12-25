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

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.item.AbsorbCrystalType;
import app.l2nx.highfive.item.LevelingSoulCrystalInfo;
import app.l2nx.highfive.item.SoulCrystal;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * Loads item enchant data.
 * @author UnAfraid
 */
@Slf4j
public class LevelUpCrystalData implements IXmlReader {

    private Map<Integer, SoulCrystal> soulCrystals = Map.of();
    private Map<Integer, Map<Integer, LevelingSoulCrystalInfo>> npcsSoulInfo = Map.of();
    private Map<Integer, SoulCrystal> loadingSoulCrystals;
    private Map<Integer, Map<Integer, LevelingSoulCrystalInfo>> loadingNpcsSoulInfo;

    protected LevelUpCrystalData() {
        load();
    }

    @Override
    public void load() {
        loadingSoulCrystals = new HashMap<>();
        loadingNpcsSoulInfo = new HashMap<>();
        parseDatapackFile("data/LevelUpCrystalData.xml");

        soulCrystals = Map.copyOf(loadingSoulCrystals);
        npcsSoulInfo = Map.copyOf(loadingNpcsSoulInfo);
        loadingSoulCrystals = null;
        loadingNpcsSoulInfo = null;
        log.info("Soul crystal data : Loaded {}", soulCrystals.size());
        log.info("Npc leveling crystal data : Loaded {}", npcsSoulInfo.size());
    }

    /**
     * Gets the enchant scroll.
     * @return Leveling SoulCrystal Information Map based NPC
     */
    public Map<Integer, Map<Integer, LevelingSoulCrystalInfo>> getNpcsSoulInfo() {
        return npcsSoulInfo;
    }

    /**
     * Gets the enchant scroll.
     * @param npcid
     * @return Leveling SoulCrystal Information map by items
     */
    public Map<Integer, LevelingSoulCrystalInfo> getNpcSoulInfo(int npcid) {
        return npcsSoulInfo.get(npcid);
    }

    /**
     * Gets the enchant scroll.
     * @return Map soul cristal based key itemid
     */
    public Map<Integer, SoulCrystal> getSoulCrystals() {
        return soulCrystals;
    }

    @Override
    public void parseDocument(Document document, File file) {
        Node first = document.getFirstChild();
        if ((first != null) && "list".equalsIgnoreCase(first.getNodeName())) {
            for (Node n = first.getFirstChild(); n != null; n = n.getNextSibling()) {
                if ("crystal".equalsIgnoreCase(n.getNodeName())) {
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("item".equalsIgnoreCase(d.getNodeName())) {
                            NamedNodeMap attrs = d.getAttributes();

                            int itemId = Integer.parseInt(
                                    attrs.getNamedItem("itemId").getNodeValue());

                            int level =
                                    Integer.parseInt(attrs.getNamedItem("level").getNodeValue());
                            int leveledItemId = Integer.parseInt(
                                    attrs.getNamedItem("leveledItemId").getNodeValue());
                            putOnce(
                                    loadingSoulCrystals,
                                    itemId,
                                    SoulCrystal.builder()
                                            .level(level)
                                            .itemId(itemId)
                                            .leveledItemId(leveledItemId)
                                            .build());
                        }
                    }
                } else if ("npc".equalsIgnoreCase(n.getNodeName())) {
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("item".equalsIgnoreCase(d.getNodeName())) {
                            NamedNodeMap attrs = d.getAttributes();

                            int npcId = parseInteger(attrs, "npcId");
                            Map<Integer, LevelingSoulCrystalInfo> temp = new HashMap<>();
                            for (Node cd = d.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                                boolean isSkillNeeded = false;
                                int chance = 5;
                                AbsorbCrystalType absorbType = AbsorbCrystalType.LAST_HIT;

                                if ("detail".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();

                                    absorbType = parseEnum(attrs, AbsorbCrystalType.class, "absorbType", absorbType);
                                    chance = parseInteger(attrs, "chance", chance);
                                    isSkillNeeded = parseBoolean(attrs, "skill", isSkillNeeded);

                                    Node att1 = attrs.getNamedItem("maxLevel");
                                    Node att2 = attrs.getNamedItem("levelList");
                                    if ((att1 == null) && (att2 == null)) {
                                        throw new IllegalArgumentException(
                                                "the NPC " + npcId + " has neither maxLevel nor levelList");
                                    }

                                    chance = (int) (chance
                                            * GameSettings.SOUL_CRYSTAL.get().chance());
                                    chance = (chance > 100) ? 100 : chance;
                                    LevelingSoulCrystalInfo info = LevelingSoulCrystalInfo.builder()
                                            .absorbCrystalType(absorbType)
                                            .skillNeeded(isSkillNeeded)
                                            .chance(chance)
                                            .build();
                                    if (att1 != null) {
                                        int maxLevel = Integer.parseInt(att1.getNodeValue());
                                        for (int i = 0; i <= maxLevel; i++) {
                                            temp.put(i, info);
                                        }
                                    } else if (att2 != null) {
                                        StringTokenizer st = new StringTokenizer(att2.getNodeValue(), ",");
                                        int tokenCount = st.countTokens();
                                        for (int i = 0; i < tokenCount; i++) {
                                            Integer value = Integer.decode(
                                                    st.nextToken().trim());
                                            temp.put(value, info);
                                        }
                                    }
                                }
                            }

                            if (temp.isEmpty()) {
                                throw new IllegalArgumentException("the NPC " + npcId + " says nothing about levels");
                            }

                            putOnce(loadingNpcsSoulInfo, npcId, Collections.unmodifiableMap(temp));
                        }
                    }
                }
            }
        }
    }

    public static LevelUpCrystalData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final LevelUpCrystalData INSTANCE = new LevelUpCrystalData();
    }
}
