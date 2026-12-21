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
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.VehiclePathPoint;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;

@SingleWriter
public class BoatManager {
    private final Int2ObjectMap<Boat> boats = new Int2ObjectLinkedOpenHashMap<>();

    public static final int TALKING_ISLAND = 1;
    public static final int GLUDIN_HARBOR = 2;
    public static final int RUNE_HARBOR = 3;

    // Boat object id to the harbor it holds, so a deleted boat frees its dock.
    private final Int2IntMap heldDocks = new Int2IntOpenHashMap();

    public static BoatManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    protected BoatManager() {}

    public Boat getNewBoat(int boatId, int x, int y, int z, int heading) {
        WorldPartition.assertOwner();
        if (!GeneralConfig.ALLOW_BOAT) {
            return null;
        }

        final StatSet npcDat = new StatSet();
        npcDat.set("npcId", boatId);
        npcDat.set("level", 0);
        npcDat.set("jClass", "boat");
        npcDat.set("baseShldDef", 0);
        npcDat.set("baseShldRate", 0);
        npcDat.set("baseAccCombat", 38);
        npcDat.set("baseEvasRate", 38);
        npcDat.set("baseCritRate", 38);

        npcDat.set("collisionRadius", 0);
        npcDat.set("collisionHeight", 0);
        npcDat.set("sex", "male");
        npcDat.set("type", "");
        npcDat.set("baseAtkRange", 0);
        npcDat.set("baseMpMax", 0);
        npcDat.set("baseCpMax", 0);
        npcDat.set("rewardExp", 0);
        npcDat.set("rewardSp", 0);
        npcDat.set("basePAtk", 0);
        npcDat.set("baseMAtk", 0);
        npcDat.set("basePAtkSpd", 0);
        npcDat.set("aggroRange", 0);
        npcDat.set("baseMAtkSpd", 0);
        npcDat.set("rhand", 0);
        npcDat.set("lhand", 0);
        npcDat.set("armor", 0);
        npcDat.set("baseWalkSpd", 0);
        npcDat.set("baseRunSpd", 0);
        npcDat.set("baseHpMax", 50000);
        npcDat.set("baseHpReg", 3.e-3f);
        npcDat.set("baseMpReg", 3.e-3f);
        npcDat.set("basePDef", 100);
        npcDat.set("baseMDef", 100);

        final Boat boat = new Boat(new CreatureTemplate(npcDat));
        boat.setHeading(heading);
        boat.setXYZInvisible(x, y, z);
        boat.spawnMe();

        boats.put(boat.getObjectId(), boat);
        return boat;
    }

    public void deleteBoat(Boat boat) {
        WorldPartition.assertOwner();
        releaseDock(boat);
        boats.remove(boat.getObjectId());
        boat.deleteMe();
    }

    public Boat getBoat(int boatId) {
        WorldPartition.assertOwner();
        return boats.get(boatId);
    }

    public void holdDock(Boat boat, int harbor) {
        WorldPartition.assertOwner();
        heldDocks.put(boat.getObjectId(), harbor);
    }

    public void releaseDock(Boat boat) {
        WorldPartition.assertOwner();
        heldDocks.remove(boat.getObjectId());
    }

    public boolean dockBusy(int h) {
        WorldPartition.assertOwner();
        return heldDocks.containsValue(h);
    }

    public void broadcastPacket(VehiclePathPoint point1, VehiclePathPoint point2, ServerPacket packet) {
        WorldPartition.assertOwner();
        broadcastPacketsToPlayers(point1, point2, packet);
    }

    public void broadcastPackets(VehiclePathPoint point1, VehiclePathPoint point2, ServerPacket... packets) {
        WorldPartition.assertOwner();
        broadcastPacketsToPlayers(point1, point2, packets);
    }

    private void broadcastPacketsToPlayers(VehiclePathPoint point1, VehiclePathPoint point2, ServerPacket... packets) {
        final double radSq = (double) GeneralConfig.BOAT_BROADCAST_RADIUS * GeneralConfig.BOAT_BROADCAST_RADIUS;
        for (Player player : World.getPlayers()) {
            final int px = player.getX();
            final int py = player.getY();

            final double dx1 = px - point1.getX();
            final double dy1 = py - point1.getY();
            final double dx1Sq = dx1 * dx1;
            final double dy1Sq = dy1 * dy1;
            if ((dx1Sq + dy1Sq) < radSq) {
                for (ServerPacket p : packets) {
                    player.sendPacket(p);
                }
                continue;
            }

            final double dx2 = px - point2.getX();
            final double dy2 = py - point2.getY();
            final double dx2Sq = dx2 * dx2;
            final double dy2Sq = dy2 * dy2;
            if ((dx2Sq + dy2Sq) < radSq) {
                for (ServerPacket p : packets) {
                    player.sendPacket(p);
                }
            }
        }
    }

    private static class SingletonHolder {
        protected static final BoatManager INSTANCE = new BoatManager();
    }
}
