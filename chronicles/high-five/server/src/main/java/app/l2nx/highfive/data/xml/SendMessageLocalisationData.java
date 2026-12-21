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

import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

/**
 * @author Mobius
 */
@Slf4j
public class SendMessageLocalisationData implements IXmlReader {

    private static final String SPLIT_STRING = "XXX";
    private static Map<String, Map<String[], String[]>> localisations = Map.of();
    private Map<String[], String[]> loadingLocalisations;

    protected SendMessageLocalisationData() {
        load();
    }

    @Override
    public void load() {
        final Map<String, Map<String[], String[]>> loaded = new HashMap<>();
        if (MultilingualSupportConfig.MULTILANG_ENABLE) {
            for (String lang : MultilingualSupportConfig.MULTILANG_ALLOWED) {
                final File file = new File("data/lang/" + lang + "/SendMessageLocalisation.xml");
                if (!file.isFile()) {
                    continue;
                }

                // The keys are arrays (identity hash), so file order keeps the first-match lookup deterministic.
                loadingLocalisations = new LinkedHashMap<>();
                parseDatapackFile("data/lang/" + lang + "/SendMessageLocalisation.xml");
                if (!loadingLocalisations.isEmpty()) {
                    loaded.put(lang, Collections.unmodifiableMap(loadingLocalisations));
                    log.info("Loaded localisations for [{}].", lang);
                }
            }
        }

        localisations = Map.copyOf(loaded);
        loadingLocalisations = null;
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(
                document,
                "list",
                listNode -> forEach(listNode, "localisation", localisationNode -> {
                    final StatSet set = new StatSet(parseAttributes(localisationNode));
                    loadingLocalisations.put(
                            set.getString("message").split(SPLIT_STRING),
                            set.getString("translation").split(SPLIT_STRING));
                }));
    }

    public static String getLocalisation(Player player, String message) {
        if (MultilingualSupportConfig.MULTILANG_ENABLE && (player != null)) {
            final Map<String[], String[]> langLocalisations = localisations.get(player.getLang());
            if (langLocalisations != null) {
                // No pretty way of doing something like this.
                // Consider using proper SystemMessages where possible.
                String[] searchMessage;
                String[] replacementMessage;
                String localisation = message;
                boolean found;
                for (Entry<String[], String[]> entry : langLocalisations.entrySet()) {
                    searchMessage = entry.getKey();
                    replacementMessage = entry.getValue();

                    // Exact match.
                    if (searchMessage.length == 1) {
                        if (searchMessage[0].equals(localisation)) {
                            return replacementMessage[0];
                        }
                    } else // Split match.
                    {
                        found = true;
                        for (String part : searchMessage) {
                            if (!localisation.contains(part)) {
                                found = false;
                                break;
                            }
                        }

                        if (found) {
                            for (int i = 0; i < searchMessage.length; i++) {
                                localisation = localisation.replace(searchMessage[i], replacementMessage[i]);
                            }
                            break;
                        }
                    }
                }

                return localisation;
            }
        }

        return message;
    }

    public static SendMessageLocalisationData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final SendMessageLocalisationData INSTANCE = new SendMessageLocalisationData();
    }
}
