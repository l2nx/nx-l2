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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AutoAttackStop;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * Attack stance task manager.
 * @author Luca Baldi
 */
@Slf4j
@SingleWriter
public class AttackStanceTaskManager implements Runnable {

    public static final long COMBAT_TIME = 15000;

    private final Object2LongLinkedOpenHashMap<Creature> attackStances = new Object2LongLinkedOpenHashMap<>();

    protected AttackStanceTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (attackStances.isEmpty()) {
            return;
        }

        final long currentTime = ClockBridge.gameMillis();
        // Removed before the callbacks, so a stance a callback starts again stays.
        try (ScratchBuffers.Snapshot<Creature> creatures = ScratchBuffers.snapshot(attackStances.keySet())) {
            for (Creature creature : creatures) {
                if ((currentTime - attackStances.getOrDefault(creature, Long.MAX_VALUE)) <= COMBAT_TIME) {
                    continue;
                }

                attackStances.removeLong(creature);
                creature.broadcastPacket(new AutoAttackStop(creature.getObjectId()));
                creature.getAI().setAutoAttacking(false);
                if (creature.isPlayer()) {
                    final Player player = creature.controller();
                    if (player.hasSummon()) {
                        player.getSummon()
                                .broadcastPacket(
                                        new AutoAttackStop(player.getSummon().getObjectId()));
                    }
                }
            }
        } catch (Exception e) {
            // Unless caught here, players remain in attack positions.
            log.warn("Error in AttackStanceTaskManager: {}", e.getMessage(), e);
        }
    }

    public void addAttackStanceTask(Creature creature) {
        WorldPartition.assertOwner();
        if (creature == null) {
            return;
        }

        if (creature.isPlayable()) {
            for (Cubic cubic : creature.controller().getCubics().values()) {
                if (cubic.getId() != Cubic.LIFE_CUBIC) {
                    cubic.doAction();
                }
            }
        }

        attackStances.put(creature, ClockBridge.gameMillis());
    }

    public void removeAttackStanceTask(Creature creature) {
        WorldPartition.assertOwner();
        Creature actor = creature;
        if (actor != null) {
            if (actor.isSummon()) {
                actor = actor.controller();
            }

            attackStances.removeLong(actor);
        }
    }

    public boolean hasAttackStanceTask(Creature creature) {
        WorldPartition.assertOwner();
        Creature actor = creature;
        if (actor != null) {
            if (actor.isSummon()) {
                actor = actor.controller();
            }

            return attackStances.containsKey(actor);
        }

        return false;
    }

    public static AttackStanceTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AttackStanceTaskManager INSTANCE = new AttackStanceTaskManager();
    }
}
