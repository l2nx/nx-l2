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
import org.w3c.dom.Node;

/**
 * @author MrNiceGuy
 */
@Slf4j
public class DynamicExpRateData implements IXmlReader {

    private static float[] expRates = new float[PlayerConfig.PLAYER_MAXIMUM_LEVEL + 1];
    private static float[] spRates = new float[PlayerConfig.PLAYER_MAXIMUM_LEVEL + 1];
    private static boolean enabled = false;

    protected DynamicExpRateData() {
        load();
    }

    @Override
    public void load() {
        parseDatapackFile("config/DynamicExpRates.xml");
    }

    @Override
    public void parseDocument(Document document, File file) {
        int count = 0;
        final float[] newExpRates = new float[PlayerConfig.PLAYER_MAXIMUM_LEVEL + 1];
        final float[] newSpRates = new float[PlayerConfig.PLAYER_MAXIMUM_LEVEL + 1];
        Arrays.fill(newExpRates, 1f);
        Arrays.fill(newSpRates, 1f);

        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equals(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("dynamic".equals(d.getNodeName())) {
                        final NamedNodeMap attrs = d.getAttributes();
                        final int level = parseInteger(attrs, "level");
                        final float exp = parseFloat(attrs, "exp");
                        final float sp = parseFloat(attrs, "sp");
                        if ((exp != 1) || (sp != 1)) {
                            newExpRates[level] = exp;
                            newSpRates[level] = sp;
                            count++;
                        }
                    }
                }
            }
        }

        expRates = newExpRates;
        spRates = newSpRates;
        enabled = count > 0;
        if (enabled) {
            log.info("Loaded dynamic rates for {} levels.", count);
        }
    }

    /**
     * @param level
     * @return the dynamic EXP rate for specified level.
     */
    public float getDynamicExpRate(int level) {
        return expRates[level];
    }

    /**
     * @param level
     * @return the dynamic SP rate for specified level.
     */
    public float getDynamicSpRate(int level) {
        return spRates[level];
    }

    /**
     * @return if dynamic rates are enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }

    public static DynamicExpRateData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final DynamicExpRateData INSTANCE = new DynamicExpRateData();
    }
}
