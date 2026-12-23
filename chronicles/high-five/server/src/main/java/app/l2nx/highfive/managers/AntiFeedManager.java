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
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntSet;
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
    private final Int2ObjectMap<Int2IntMap> eventIPs = new Int2ObjectLinkedOpenHashMap<>();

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
        eventIPs.putIfAbsent(eventId, new Int2IntLinkedOpenHashMap());
    }

    public boolean tryAddPlayer(int eventId, Player player, int max) {
        WorldPartition.assertOwner();
        return tryAddClient(eventId, player.getClient(), max);
    }

    /** Counts the connection unless the IP would exceed {@code max} plus its whitelist allowance. */
    public boolean tryAddClient(int eventId, GameClient client, int max) {
        WorldPartition.assertOwner();
        if (client == null) {
            return false;
        }

        final Int2IntMap event = eventIPs.get(eventId);
        if (event == null) {
            return false;
        }

        final int addrHash = client.getIp().hashCode();
        final int connectionCount = event.get(addrHash);
        if ((connectionCount + 1) <= (max + DualboxCheckConfig.DUALBOX_CHECK_WHITELIST.getOrDefault(addrHash, 0))) {
            event.put(addrHash, connectionCount + 1);
            return true;
        }

        return false;
    }

    public boolean removePlayer(int eventId, Player player) {
        WorldPartition.assertOwner();
        return removeClient(eventId, player.getClient());
    }

    /** Returns false when the IP has no entry or this was its last connection, which drops the entry. */
    public boolean removeClient(int eventId, GameClient client) {
        WorldPartition.assertOwner();
        if (client == null) {
            return false;
        }

        final Int2IntMap event = eventIPs.get(eventId);
        if (event == null) {
            return false;
        }

        final int addrHash = client.getIp().hashCode();
        if (!event.containsKey(addrHash)) {
            return false;
        }

        final int connectionCount = event.get(addrHash) - 1;
        if (connectionCount == 0) {
            event.remove(addrHash);
            return false;
        }

        event.put(addrHash, connectionCount);
        return true;
    }

    public void onDisconnect(GameClient client) {
        WorldPartition.assertOwner();
        if (client == null) {
            return;
        }

        final Player player = client.getPlayer();
        if (player == null) {
            return;
        }

        if (player.isInOfflineMode()) {
            return;
        }

        final String clientIp = client.getIp();
        if (clientIp == null) {
            return;
        }

        // removeClient changes only the inner per-event maps, never this walk's key set.
        for (Int2ObjectMap.Entry<Int2IntMap> entry : eventIPs.int2ObjectEntrySet()) {
            final int eventId = entry.getIntKey();
            if (eventId == OLYMPIAD_ID) {
                final Int2IntMap event = entry.getValue();
                final int addrHash = clientIp.hashCode();
                if (event.containsKey(addrHash)
                        && (OlympiadManager.getInstance().isRegistered(player) || (player.getOlympiadGameId() != -1))) {
                    event.put(addrHash, event.get(addrHash) - 1);
                }
            } else {
                removeClient(eventId, client);
            }
        }
    }

    public void clear(int eventId) {
        WorldPartition.assertOwner();
        final Int2IntMap event = eventIPs.get(eventId);
        if (event != null) {
            event.clear();
        }
    }

    public int getLimit(Player player, int max) {
        WorldPartition.assertOwner();
        return getLimit(player.getClient(), max);
    }

    public int getLimit(GameClient client, int max) {
        WorldPartition.assertOwner();
        if (client == null) {
            return max;
        }

        final Integer addrHash = client.getIp().hashCode();
        int limit = max;
        final Integer whiteListLimit = DualboxCheckConfig.DUALBOX_CHECK_WHITELIST.get(addrHash);
        if (whiteListLimit != null) {
            if (whiteListLimit < 1) // A whitelist value of 0 or less means unlimited connections.
            {
                return Integer.MAX_VALUE;
            }

            limit += whiteListLimit;
        }

        return limit;
    }

    public static AntiFeedManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AntiFeedManager INSTANCE = new AntiFeedManager();
    }
}
