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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

/**
 * This class holds parameter, specific to certain NPCs.<br>
 * It can be either general parameters overridden for certain NPC instance instead of template parameters(aggro range, for example), or some optional parameters, handled by datapack scripts.<br>
 * @author GKR
 */
public class NpcPersonalAIData {
    private Map<String, Map<String, Integer>> aiData = Map.of();
    private Map<String, Map<String, Integer>> loadingAiData;

    /**
     * Instantiates a new table.
     */
    protected NpcPersonalAIData() {}

    /**
     * Carries the published entries over: a spawn reload keeps the regular spawns and their names.
     */
    void startLoading() {
        loadingAiData = new HashMap<>(aiData);
    }

    void publish() {
        aiData = Collections.unmodifiableMap(loadingAiData);
        loadingAiData = null;
    }

    /**
     * Stores data for given spawn.
     * @param spawnDat spawn to process
     * @param data Map of AI values
     */
    void storeData(Spawn spawnDat, Map<String, Integer> data) {
        if ((data != null) && !data.isEmpty()) {
            // Check for spawn name. Since spawn name is key for AI Data, generate random name, if spawn name isn't
            // specified.
            if (spawnDat.getName() == null) {
                spawnDat.setName(Long.toString(ClockBridge.random().nextLong()));
            }

            loadingAiData.put(spawnDat.getName(), Collections.unmodifiableMap(data));
        }
    }

    // The spawn load spawns npcs while it parses, and they read their own entries before the load publishes.
    private Map<String, Map<String, Integer>> current() {
        return loadingAiData != null ? loadingAiData : aiData;
    }

    /**
     * Gets AI value with given spawnName and paramName
     * @param spawnName spawn name to check
     * @param paramName parameter to check
     * @return value of given parameter for given spawn name
     */
    public int getAIValue(String spawnName, String paramName) {
        return hasAIValue(spawnName, paramName) ? current().get(spawnName).get(paramName) : -1;
    }

    /**
     * Verifies if there is AI value with given spawnName and paramName
     * @param spawnName spawn name to check
     * @param paramName parameter name to check
     * @return {@code true} if parameter paramName is set for spawn spawnName, {@code false} otherwise
     */
    public boolean hasAIValue(String spawnName, String paramName) {
        if (spawnName == null) {
            return false;
        }

        final Map<String, Integer> params = current().get(spawnName);
        return (params != null) && params.containsKey(paramName);
    }

    /**
     * Initializes npc parameters by specified values.
     * @param npc NPC to process
     * @param spawn link to NPC's spawn
     * @param spawnName name of spawn
     */
    public void initializeNpcParameters(Npc npc, Spawn spawn, String spawnName) {
        final Map<String, Integer> map = current().get(spawnName);
        if (map != null) {

            try {
                // for (String key : map.keySet())
                for (Entry<String, Integer> entry : map.entrySet()) {
                    final String key = entry.getKey();
                    switch (key) {
                        case "disableRandomAnimation": {
                            npc.setRandomAnimationEnabled((entry.getValue() == 0));
                            break;
                        }
                        case "disableRandomWalk": {
                            final boolean enable = entry.getValue() == 0;
                            npc.setRandomWalking(enable);
                            spawn.setRandomWalking(enable);
                            break;
                        }
                    }
                }
            } catch (Exception e) {
                // Do nothing.
            }
        }
    }

    /**
     * Gets the single instance of NpcTable.
     * @return single instance of NpcTable
     */
    public static NpcPersonalAIData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final NpcPersonalAIData INSTANCE = new NpcPersonalAIData();
    }
}
