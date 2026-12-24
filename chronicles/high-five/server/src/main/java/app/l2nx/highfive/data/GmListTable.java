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
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Stream;

/**
 * @author UnAfraid, Mobius
 */
@SingleWriter
public class GmListTable {
    /** With whether the entry is hidden from players. Who is no game master any more counts for nothing here. */
    private final Map<Player, Boolean> entries = new LinkedHashMap<>();

    public List<Player> getAllGms(boolean includeHidden) {
        WorldPartition.assertOwner();
        return visible(includeHidden).toList();
    }

    public List<String> getAllGmNames(boolean includeHidden) {
        WorldPartition.assertOwner();
        return visible(includeHidden)
                .map(gm -> entries.get(gm) ? gm.getName() + " (invis)" : gm.getName())
                .toList();
    }

    public boolean isListed(Player player) {
        WorldPartition.assertOwner();
        return Boolean.FALSE.equals(entries.get(player)) && player.isGM();
    }

    public void addGm(Player player, boolean hidden) {
        WorldPartition.assertOwner();
        entries.put(player, hidden);
    }

    /** Hidden until the game master enters the public list by a command; an entry it has stays as it is. */
    public void addNewGm(Player player) {
        WorldPartition.assertOwner();
        entries.putIfAbsent(player, true);
    }

    public void deleteGm(Player player) {
        WorldPartition.assertOwner();
        entries.remove(player);
    }

    public boolean isGmOnline(boolean includeHidden) {
        WorldPartition.assertOwner();
        return visible(includeHidden).findAny().isPresent();
    }

    public void broadcastMessageToGMs(String message) {
        WorldPartition.assertOwner();
        Replication.tell(getAllGms(true), MessageShown.of(MessageKey.PLAIN_TEXT, new MessageParam.Text(message)));
    }

    private Stream<Player> visible(boolean includeHidden) {
        return entries.entrySet().stream()
                .filter(entry -> includeHidden || !entry.getValue())
                .map(Entry::getKey)
                .filter(Player::isGM);
    }

    public static GmListTable getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final GmListTable INSTANCE = new GmListTable();
    }
}
