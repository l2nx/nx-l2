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
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.Cubics;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Attack stance task manager.
 * @author Luca Baldi
 */
@SingleWriter
public class AttackStanceTaskManager implements Runnable {

    public static final long COMBAT_TIME = 15000;

    // A great fight ends for all within one second, and each has a crowd of viewers.
    private final DueInTurns<Creature> stances = new DueInTurns<>(AttackStanceTaskManager::end);

    protected AttackStanceTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        stances.run();
    }

    private static void end(Creature creature) {
        Replication.emit(creature, AttackStanceChanged.over(creature));
        creature.getAI().setAutoAttacking(false);
        if ((creature instanceof Player player) && player.hasSummon()) {
            Replication.emit(player.getSummon(), AttackStanceChanged.over(player.getSummon()));
        }
    }

    public void addAttackStanceTask(Creature creature) {
        WorldPartition.assertOwner();
        if (creature == null) {
            return;
        }

        if (creature.isPlayable()) {
            for (Cubic cubic : Cubics.of(creature.controller())) {
                if (cubic.getId() != Cubic.LIFE_CUBIC) {
                    cubic.doAction();
                }
            }
        }

        stances.put(creature, ClockBridge.gameMillis() + COMBAT_TIME);
    }

    public void removeAttackStanceTask(Creature creature) {
        WorldPartition.assertOwner();
        Creature actor = creature;
        if (actor != null) {
            if (actor.isSummon()) {
                actor = actor.controller();
            }

            stances.cancel(actor);
        }
    }

    public boolean hasAttackStanceTask(Creature creature) {
        WorldPartition.assertOwner();
        Creature actor = creature;
        if (actor != null) {
            if (actor.isSummon()) {
                actor = actor.controller();
            }

            return stances.timeOf(actor) != DueInTurns.NEVER;
        }

        return false;
    }

    /** The players in a fight now. */
    public List<Player> getPlayers() {
        WorldPartition.assertOwner();
        return stances.entries().stream()
                .filter(Player.class::isInstance)
                .map(Player.class::cast)
                .toList();
    }

    public static AttackStanceTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AttackStanceTaskManager INSTANCE = new AttackStanceTaskManager();
    }
}
