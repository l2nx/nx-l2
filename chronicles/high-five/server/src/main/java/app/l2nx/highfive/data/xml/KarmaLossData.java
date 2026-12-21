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

import app.l2nx.highfive.config.PlayerConfig;
import java.io.File;
import java.util.Arrays;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;

/**
 * @author Mobius
 */
@Slf4j
public class KarmaLossData implements IXmlReader {

    private double[] levelModifiers;
    private double[] loadingLevelModifiers;

    protected KarmaLossData() {
        load();
    }

    @Override
    public void load() {
        loadingLevelModifiers = new double[PlayerConfig.PLAYER_MAXIMUM_LEVEL];
        Arrays.fill(loadingLevelModifiers, 1d);
        parseDatapackFile("data/stats/players/karmaLoss.xml");
        levelModifiers = loadingLevelModifiers;
        loadingLevelModifiers = null;
        log.info("Loaded {} modifiers.", (levelModifiers.length - 1));
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                listNode -> forEach(listNode, "modifier", modifierNode -> {
                    final NamedNodeMap attrs = modifierNode.getAttributes();
                    final int level = parseInteger(attrs, "level");
                    if (level >= PlayerConfig.PLAYER_MAXIMUM_LEVEL) {
                        return;
                    }

                    loadingLevelModifiers[level] = parseDouble(attrs, "val");
                }));
    }

    /**
     * Retrieves the karma modifier for a given level.<br>
     * This modifier is used to calculate the amount of karma lost upon death for players at the specified level.
     * @param level the level for which the karma modifier is requested
     * @return the {@code double} modifier associated with the specified level, used to calculate karma loss
     */
    public double getModifier(int level) {
        if (level >= PlayerConfig.PLAYER_MAXIMUM_LEVEL) {
            log.warn("Requested too high level ({}).", level);
            return levelModifiers[levelModifiers.length - 1];
        }

        return levelModifiers[level];
    }

    public static KarmaLossData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final KarmaLossData INSTANCE = new KarmaLossData();
    }
}
