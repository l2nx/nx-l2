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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AbstractNpcInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FakePlayerInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerObjectInfo;
import app.l2nx.highfive.partition.WorldPartition;

@SingleWriter
public class WaterZone extends ZoneType {
    public WaterZone(int id) {
        super(id);
    }

    @Override
    protected void onEnter(Creature creature) {
        creature.setInsideZone(ZoneId.WATER, true);

        // TODO: update to only send speed status when that packet is known
        if (creature.isPlayer()) {
            final Player player = creature.asPlayer();
            if (player.isTransformed() && !player.getTransformation().canSwim()) {
                creature.stopTransformation(true);
            } else {
                player.broadcastUserInfo();
            }
        } else if (creature.isNpc()) {
            World.forEachVisibleObject(creature, Player.class, player -> {
                if (creature.isFakePlayer()) {
                    player.sendPacket(new FakePlayerInfo(creature.asNpc()));
                } else if (creature.getRunSpeed() == 0) {
                    player.sendPacket(new ServerObjectInfo(creature.asNpc(), player));
                } else {
                    player.sendPacket(new AbstractNpcInfo.NpcInfo(creature.asNpc(), player));
                }
            });
        }
    }

    @Override
    protected void onExit(Creature creature) {
        creature.setInsideZone(ZoneId.WATER, false);

        // TODO: update to only send speed status when that packet is known
        if (creature.isPlayer()) {
            if (!creature.isInsideZone(ZoneId.WATER)) {
                creature.asPlayer().stopWaterTask();
            }

            if (!creature.isTeleporting()) {
                creature.asPlayer().broadcastUserInfo();
            }
        } else if (creature.isNpc()) {
            World.forEachVisibleObject(creature, Player.class, player -> {
                if (creature.isFakePlayer()) {
                    player.sendPacket(new FakePlayerInfo(creature.asNpc()));
                } else if (creature.getRunSpeed() == 0) {
                    player.sendPacket(new ServerObjectInfo(creature.asNpc(), player));
                } else {
                    player.sendPacket(new AbstractNpcInfo.NpcInfo(creature.asNpc(), player));
                }
            });
        }
    }

    public int getWaterZ() {
        WorldPartition.assertOwner();
        return getZone().getHighZ();
    }
}
