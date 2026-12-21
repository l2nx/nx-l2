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

import app.l2nx.highfive.mechanics.fishing.FishingMonster;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * This class holds the Fishing Monsters information.
 * @author nonom
 */
@Slf4j
public class FishingMonstersData implements IXmlReader {
    private Map<Integer, FishingMonster> fishingMonstersData = Map.of();
    private Map<Integer, FishingMonster> loadingFishingMonstersData;

    /**
     * Instantiates a new fishing monsters data.
     */
    protected FishingMonstersData() {
        load();
    }

    @Override
    public void load() {
        loadingFishingMonstersData = new HashMap<>();
        parseDatapackFile("data/stats/fishing/fishingMonsters.xml");
        // A view, not Map.copyOf: the first match of getFishingMonster keeps an order independent of the JVM run.
        fishingMonstersData = Collections.unmodifiableMap(loadingFishingMonstersData);
        loadingFishingMonstersData = null;
        log.info("Loaded {} fishing monsters.", fishingMonstersData.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("fishingMonster".equalsIgnoreCase(d.getNodeName())) {
                        final NamedNodeMap attrs = d.getAttributes();
                        final StatSet set = new StatSet();
                        for (int i = 0; i < attrs.getLength(); i++) {
                            final Node att = attrs.item(i);
                            set.set(att.getNodeName(), att.getNodeValue());
                        }

                        final FishingMonster fishingMonster = new FishingMonster(set);
                        loadingFishingMonstersData.put(fishingMonster.getFishingMonsterId(), fishingMonster);
                    }
                }
            }
        }
    }

    /**
     * Gets the fishing monster.
     * @param level the fisherman level
     * @return a fishing monster given the fisherman level
     */
    public FishingMonster getFishingMonster(int level) {
        for (FishingMonster fishingMonster : fishingMonstersData.values()) {
            if ((level >= fishingMonster.getUserMinLevel()) && (level <= fishingMonster.getUserMaxLevel())) {
                return fishingMonster;
            }
        }

        return null;
    }

    /**
     * Gets the fishing monster by Id.
     * @param id the fishing monster Id
     * @return the fishing monster by Id
     */
    public FishingMonster getFishingMonsterById(int id) {
        return fishingMonstersData.get(id);
    }

    /**
     * Gets the single instance of FishingMonsterData.
     * @return single instance of FishingMonsterData
     */
    public static FishingMonstersData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final FishingMonstersData INSTANCE = new FishingMonstersData();
    }
}
