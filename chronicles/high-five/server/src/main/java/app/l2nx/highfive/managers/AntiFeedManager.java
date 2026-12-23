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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SingleWriter
public class AntiFeedManager {

    private static final Logger ACCOUNTING_LOG = LoggerFactory.getLogger("accounting");

    public static final int GAME_ID = 0;
    public static final int OLYMPIAD_ID = 1;
    public static final int TVT_ID = 2;
    public static final int L2EVENT_ID = 3;
    public static final int OFFLINE_PLAY = 4;

    // The latest death last.
    private final Int2LongLinkedOpenHashMap lastDeathTimes = new Int2LongLinkedOpenHashMap();
    private final Int2ObjectMap<Places> places = new Int2ObjectLinkedOpenHashMap<>();

    protected AntiFeedManager() {}

    public void setLastDeathTime(int objectId) {
        WorldPartition.assertOwner();
        final long now = ClockBridge.gameMillis();
        while (!lastDeathTimes.isEmpty()
                && ((now - lastDeathTimes.get(lastDeathTimes.firstIntKey())) >= PvpConfig.ANTIFEED_INTERVAL)) {
            lastDeathTimes.removeFirstLong();
        }
        if (PvpConfig.ANTIFEED_INTERVAL > 0) {
            lastDeathTimes.putAndMoveToLast(objectId, now);
        }
    }

    /** @return whose death is remembered, the latest last */
    IntSet recentDeaths() {
        return lastDeathTimes.keySet();
    }

    public boolean check(Creature attacker, Creature target) {
        WorldPartition.assertOwner();
        if (!PvpConfig.ANTIFEED_ENABLE) {
            return true;
        }

        if (target == null) {
            return false;
        }

        final Player targetPlayer = target.controller();
        if (targetPlayer == null) {
            return false;
        }

        // Offline-mode players are not valid targets.
        if (targetPlayer.getClient().isDetached()) {
            return false;
        }

        if ((PvpConfig.ANTIFEED_INTERVAL > 0)
                && lastDeathTimes.containsKey(targetPlayer.getObjectId())
                && ((ClockBridge.gameMillis() - lastDeathTimes.get(targetPlayer.getObjectId()))
                        < PvpConfig.ANTIFEED_INTERVAL)) {
            return false;
        }

        if (PvpConfig.ANTIFEED_DUALBOX && (attacker != null)) {
            final Player attackerPlayer = attacker.controller();
            if (attackerPlayer == null) {
                return false;
            }

            final GameClient targetClient = targetPlayer.getClient();
            final GameClient attackerClient = attackerPlayer.getClient();
            if ((targetClient == null)
                    || (attackerClient == null)
                    || targetClient.isDetached()
                    || attackerClient.isDetached()) {
                return !PvpConfig.ANTIFEED_DISCONNECTED_AS_DUALBOX;
            }

            return !targetClient.getIp().equals(attackerClient.getIp());
        }

        return true;
    }

    public void clear() {
        WorldPartition.assertOwner();
        lastDeathTimes.clear();
    }

    public void registerEvent(int eventId) {
        WorldPartition.assertOwner();
        places.putIfAbsent(eventId, new Places());
    }

    /**
     * Takes a place for the character at the address of its connection. It keeps the one it has.
     *
     * @return {@code false} when the address has no place left
     */
    public boolean tryAddPlayer(int eventId, Player player, int max) {
        WorldPartition.assertOwner();
        return tryAdd(eventId, player.getObjectId(), player.getClient(), max);
    }

    /** As {@link #tryAddPlayer}, for a connection that has no character yet. */
    public boolean tryAddClient(int eventId, GameClient client, int max) {
        WorldPartition.assertOwner();
        return tryAdd(eventId, client, client, max);
    }

    private boolean tryAdd(int eventId, Object holder, GameClient client, int max) {
        final Places event = places.get(eventId);
        if ((client == null) || (event == null)) {
            return false;
        }
        return event.take(holder, client.getIp(), getLimit(client, max));
    }

    public void removePlayer(int eventId, Player player) {
        WorldPartition.assertOwner();
        removeCharacter(eventId, player.getObjectId());
    }

    /** Also of a character that has left the game. */
    public void removeCharacter(int eventId, int handle) {
        WorldPartition.assertOwner();
        giveBack(eventId, handle);
    }

    public void removeClient(int eventId, GameClient client) {
        WorldPartition.assertOwner();
        giveBack(eventId, client);
    }

    private void giveBack(int eventId, Object holder) {
        final Places event = places.get(eventId);
        if (event != null) {
            event.giveBack(holder);
        }
    }

    /**
     * The connection and its character leave the world. The Olympiad knows itself how long a noble needs its place.
     *
     * @param client {@code null} for a character without a connection
     * @param player {@code null} for a connection without a character
     */
    public void onDisconnect(GameClient client, Player player) {
        WorldPartition.assertOwner();
        if (client != null) {
            giveBack(GAME_ID, client);
        }
        if (player == null) {
            return;
        }
        for (Int2ObjectMap.Entry<Places> event : places.int2ObjectEntrySet()) {
            if (event.getIntKey() != OLYMPIAD_ID) {
                event.getValue().giveBack(player.getObjectId());
            }
        }
    }

    public void clear(int eventId) {
        WorldPartition.assertOwner();
        if (places.containsKey(eventId)) {
            places.put(eventId, new Places());
        }
    }

    public int getLimit(Player player, int max) {
        WorldPartition.assertOwner();
        return getLimit(player.getClient(), max);
    }

    public int getLimit(GameClient client, int max) {
        WorldPartition.assertOwner();
        final Integer more = client == null ? null : DualboxCheckConfig.DUALBOX_CHECK_WHITELIST.get(client.getIp());
        if (more == null) {
            return max;
        }
        // 0 or less means unlimited connections.
        return more < 1 ? Integer.MAX_VALUE : max + more;
    }

    /** Who has a place of one event, and how many each address has. */
    private static final class Places {
        // By the handle of a character or by a connection.
        private final Map<Object, String> addresses = new HashMap<>();
        private final Object2IntOpenHashMap<String> taken = new Object2IntOpenHashMap<>();

        private boolean take(Object holder, String address, int most) {
            if (addresses.containsKey(holder)) {
                return true;
            }
            if (taken.getInt(address) >= most) {
                return false;
            }
            addresses.put(holder, address);
            taken.addTo(address, 1);
            return true;
        }

        private void giveBack(Object holder) {
            final String address = addresses.remove(holder);
            if ((address != null) && (taken.addTo(address, -1) == 1)) {
                taken.removeInt(address);
            }
        }
    }

    public static AntiFeedManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AntiFeedManager INSTANCE = new AntiFeedManager();
    }
}
