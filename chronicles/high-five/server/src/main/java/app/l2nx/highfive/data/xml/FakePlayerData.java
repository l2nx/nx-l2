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

import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Mobius
 */
@Slf4j
public class FakePlayerData {

    private Map<String, String> fakePlayerNames = Map.of();
    private Map<String, Integer> fakePlayerIds = Map.of();
    private Set<String> talkableFakePlayerNames = Set.of();

    protected FakePlayerData() {}

    void load(Collection<NpcTemplate> templates) {
        final Map<String, String> loadingNames = new HashMap<>();
        final Map<String, Integer> loadingIds = new HashMap<>();
        final Set<String> loadingTalkableNames = new HashSet<>();
        for (NpcTemplate template : templates) {
            if (!template.isFakePlayer()) {
                continue;
            }

            final String name = template.getName();
            final String lowercaseName = name.toLowerCase();
            loadingIds.put(name, template.getId());
            loadingNames.put(lowercaseName, name);
            if (template.getFakePlayerInfo().isTalkable()) {
                loadingTalkableNames.add(lowercaseName);
            }
        }

        fakePlayerNames = Map.copyOf(loadingNames);
        fakePlayerIds = Map.copyOf(loadingIds);
        talkableFakePlayerNames = Set.copyOf(loadingTalkableNames);
    }

    public void report() {
        if (FakePlayersConfig.FAKE_PLAYERS_ENABLED) {
            log.info("Loaded {} templates.", fakePlayerIds.size());
        } else {
            log.info("Disabled.");
        }
    }

    /**
     * Retrieves the NPC ID associated with the given fake player name.
     * @param name the name of the fake player
     * @return the NPC ID corresponding to the given name, or {@code null} if no match is found
     */
    public int getNpcIdByName(String name) {
        return fakePlayerIds.get(name);
    }

    /**
     * Retrieves the properly formatted name of a fake player, given a case-insensitive name lookup.
     * @param name the name of the fake player (case-insensitive)
     * @return the correctly formatted name of the fake player, or {@code null} if no match is found
     */
    public String getProperName(String name) {
        return fakePlayerNames.get(name.toLowerCase());
    }

    /**
     * Checks if a fake player with the given name is marked as talkable.
     * @param name the name of the fake player (case-insensitive)
     * @return {@code true} if the fake player with the given name is talkable, {@code false} otherwise
     */
    public boolean isTalkable(String name) {
        return talkableFakePlayerNames.contains(name.toLowerCase());
    }

    public static FakePlayerData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final FakePlayerData INSTANCE = new FakePlayerData();
    }
}
