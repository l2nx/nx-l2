/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
import java.util.List;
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
    private List<Fish> fishes = List.of();
    private List<Fish> loadingFishes;

    /**
     * Instantiates a new fish data.
     */
    protected FishData() {
        load();
    }

    @Override
    public void load() {
        loadingFishes = new ArrayList<>();
        parseDatapackFile("data/stats/fishing/fishes.xml");
        fishes = List.copyOf(loadingFishes);
        loadingFishes = null;
        log.info("Loaded {} fishes.", fishes.size());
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
                        if (fish.getBiteCheckTenths() <= 0) {
                            log.warn(
                                    "Skipping fish {} with a non-positive gutsCheckTime: {}",
                                    fish.getFishId(),
                                    fish.getBiteCheckTenths());
                            continue;
                        }

                        loadingFishes.add(fish);
                    }
                }
            }
        }
    }

    public List<Fish> getFish(int level) {
        return fishes.stream().filter(fish -> fish.getFishLevel() == level).toList();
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
