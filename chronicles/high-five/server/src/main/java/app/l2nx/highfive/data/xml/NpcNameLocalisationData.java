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
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

/**
 * @author Mobius
 */
@Slf4j
public class NpcNameLocalisationData implements IXmlReader {

    private Map<String, Map<Integer, String[]>> localisations = Map.of();
    private Map<Integer, String[]> loadingLocalisations;

    protected NpcNameLocalisationData() {
        load();
    }

    @Override
    public void load() {
        final Map<String, Map<Integer, String[]>> loaded = new HashMap<>();
        if (MultilingualSupportConfig.MULTILANG_ENABLE) {
            for (String lang : MultilingualSupportConfig.MULTILANG_ALLOWED) {
                final File file = new File("data/lang/" + lang + "/NpcNameLocalisation.xml");
                if (!file.isFile()) {
                    continue;
                }

                loadingLocalisations = new HashMap<>();
                parseDatapackFile("data/lang/" + lang + "/NpcNameLocalisation.xml");
                if (!loadingLocalisations.isEmpty()) {
                    loaded.put(lang, Map.copyOf(loadingLocalisations));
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
                            set.getInt("id"), new String[] {set.getString("name"), set.getString("title")});
                }));
    }

    /**
     * Retrieves the localization data for a specified NPC in a given language.
     * @param lang the language code for localization (e.g., "en", "fr").
     * @param id the unique identifier of the NPC.
     * @return a {@code String[]} array containing the NPC's name and title, or {@code null} if the localization data does not exist for the given language and ID.
     */
    public String[] getLocalisation(String lang, int id) {
        final Map<Integer, String[]> langLocalisations = localisations.get(lang);
        if (langLocalisations != null) {
            return langLocalisations.get(id);
        }

        return null;
    }

    /**
     * Checks if localization data exists for a specified NPC ID across all available languages.
     * @param id the unique identifier of the NPC.
     * @return {@code true} if localization data exists for the specified NPC ID in any language, {@code false} otherwise.
     */
    public boolean hasLocalisation(int id) {
        for (Map<Integer, String[]> data : localisations.values()) {
            if (data.containsKey(id)) {
                return true;
            }
        }

        return false;
    }

    public static NpcNameLocalisationData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final NpcNameLocalisationData INSTANCE = new NpcNameLocalisationData();
    }
}
