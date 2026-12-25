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

import app.l2nx.highfive.mechanics.fishing.FishingRod;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * This class holds the Fishing Rods information.
 * @author nonom
 */
@Slf4j
public class FishingRodsData implements IXmlReader {
    private Map<Integer, FishingRod> fishingRods = Map.of();
    private Map<Integer, FishingRod> loadingFishingRods;

    /**
     * Instantiates a new fishing rods data.
     */
    protected FishingRodsData() {
        load();
    }

    @Override
    public void load() {
        loadingFishingRods = new HashMap<>();
        parseDatapackFile("data/stats/fishing/fishingRods.xml");
        fishingRods = Map.copyOf(loadingFishingRods);
        loadingFishingRods = null;
        log.info("Loaded {} fishing rods.", fishingRods.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("fishingRod".equalsIgnoreCase(d.getNodeName())) {
                        final NamedNodeMap attrs = d.getAttributes();
                        final StatSet set = new StatSet();
                        for (int i = 0; i < attrs.getLength(); i++) {
                            final Node att = attrs.item(i);
                            set.set(att.getNodeName(), att.getNodeValue());
                        }

                        final FishingRod fishingRod = new FishingRod(set);
                        putOnce(loadingFishingRods, fishingRod.getFishingRodItemId(), fishingRod);
                    }
                }
            }
        }
    }

    /**
     * Gets the fishing rod.
     * @param itemId the item id
     * @return A fishing Rod by Item Id
     */
    public FishingRod getFishingRod(int itemId) {
        return fishingRods.get(itemId);
    }

    /**
     * Gets the single instance of FishingRodsData.
     * @return single instance of FishingRodsData
     */
    public static FishingRodsData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final FishingRodsData INSTANCE = new FishingRodsData();
    }
}
