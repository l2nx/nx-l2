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
package app.l2nx.highfive.data;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

/**
 * @author UnAfraid, Mobius
 */
@SingleWriter
public class GmListTable {

    private final Map<Player, Boolean> gms = new LinkedHashMap<>();

    public List<Player> getAllGms(boolean includeHidden) {
        WorldPartition.assertOwner();
        final List<Player> result = new ArrayList<>();
        for (Entry<Player, Boolean> entry : gms.entrySet()) {
            if (includeHidden || !entry.getValue()) {
                result.add(entry.getKey());
            }
        }

        return result;
    }

    public List<String> getAllGmNames(boolean includeHidden) {
        WorldPartition.assertOwner();
        final List<String> result = new ArrayList<>();
        for (Entry<Player, Boolean> entry : gms.entrySet()) {
            if (!entry.getValue()) {
                result.add(entry.getKey().getName());
            } else if (includeHidden) {
                result.add(entry.getKey().getName() + " (invis)");
            }
        }

        return result;
    }

    public void addGm(Player player, boolean hidden) {
        WorldPartition.assertOwner();
        gms.put(player, hidden);
    }

    public void deleteGm(Player player) {
        WorldPartition.assertOwner();
        gms.remove(player);
    }

    public boolean isGmOnline(boolean includeHidden) {
        WorldPartition.assertOwner();
        for (Boolean hidden : gms.values()) {
            if (includeHidden || !hidden) {
                return true;
            }
        }

        return false;
    }

    public void broadcastMessageToGMs(String message) {
        WorldPartition.assertOwner();
        for (Player player : getAllGms(true)) {
            player.sendMessage(message);
        }
    }

    public static GmListTable getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final GmListTable INSTANCE = new GmListTable();
    }
}
