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

import app.l2nx.highfive.mechanics.fishing.Fish;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * This class holds the Fish information.
 * @author nonom
 */
@Slf4j
public class FishData implements IXmlReader {
    private Map<Integer, Fish> fishNormal = Map.of();
    private Map<Integer, Fish> fishEasy = Map.of();
    private Map<Integer, Fish> fishHard = Map.of();
    private Map<Integer, Fish> loadingFishNormal;
    private Map<Integer, Fish> loadingFishEasy;
    private Map<Integer, Fish> loadingFishHard;

    /**
     * Instantiates a new fish data.
     */
    protected FishData() {
        load();
    }

    @Override
    public void load() {
        loadingFishEasy = new HashMap<>();
        loadingFishNormal = new HashMap<>();
        loadingFishHard = new HashMap<>();
        parseDatapackFile("data/stats/fishing/fishes.xml");
        fishEasy = Collections.unmodifiableMap(loadingFishEasy);
        fishNormal = Collections.unmodifiableMap(loadingFishNormal);
        fishHard = Collections.unmodifiableMap(loadingFishHard);
        loadingFishEasy = null;
        loadingFishNormal = null;
        loadingFishHard = null;
        log.info("Loaded {} fishes.", (fishEasy.size() + fishNormal.size() + fishHard.size()));
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("fish".equalsIgnoreCase(d.getNodeName())) {
                        final NamedNodeMap attrs = d.getAttributes();
                        final StatSet set = new StatSet();
                        for (int i = 0; i < attrs.getLength(); i++) {
                            final Node att = attrs.item(i);
                            set.set(att.getNodeName(), att.getNodeValue());
                        }

                        final Fish fish = new Fish(set);
                        if (fish.getGutsCheckTime() <= 0) {
                            log.warn(
                                    "Skipping fish {} with a non-positive gutsCheckTime: {}",
                                    fish.getFishId(),
                                    fish.getGutsCheckTime());
                            continue;
                        }

                        switch (fish.getFishGrade()) {
                            case 0: {
                                loadingFishEasy.put(fish.getFishId(), fish);
                                break;
                            }
                            case 1: {
                                loadingFishNormal.put(fish.getFishId(), fish);
                                break;
                            }
                            case 2: {
                                loadingFishHard.put(fish.getFishId(), fish);
                                break;
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Gets the fish.
     * @param level the fish Level
     * @param group the fish Group
     * @param grade the fish Grade
     * @return List of Fish that can be fished
     */
    public List<Fish> getFish(int level, int group, int grade) {
        final List<Fish> result = new ArrayList<>();
        Map<Integer, Fish> fish = null;
        switch (grade) {
            case 0: {
                fish = fishEasy;
                break;
            }
            case 1: {
                fish = fishNormal;
                break;
            }
            case 2: {
                fish = fishHard;
                break;
            }
            default: {
                log.warn("Unmanaged fish grade!");
                return result;
            }
        }

        for (Fish f : fish.values()) {
            if ((f.getFishLevel() != level) || (f.getFishGroup() != group)) {
                continue;
            }

            result.add(f);
        }

        if (result.isEmpty()) {
            log.warn("Cannot find any fish for level: {} group: {} and grade: {}!", level, group, grade);
        }

        return result;
    }

    /**
     * Gets the single instance of FishData.
     * @return single instance of FishData
     */
    public static FishData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final FishData INSTANCE = new FishData();
    }
}
