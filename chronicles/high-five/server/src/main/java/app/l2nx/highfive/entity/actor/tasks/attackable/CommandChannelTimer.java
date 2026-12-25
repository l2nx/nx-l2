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
package app.l2nx.highfive.entity.actor.tasks.attackable;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.TimeUnit;

/**
 * @author xban1x
 */
public class CommandChannelTimer implements Runnable {
    private final Attackable attackable;

    public CommandChannelTimer(Attackable attackable) {
        this.attackable = attackable;
    }

    @Override
    public void run() {
        if (attackable == null) {
            return;
        }

        if ((ClockBridge.gameMillis() - attackable.getCommandChannelLastAttack())
                > GameSettings.LOOT.get().raidRights().lasts().toMillis()) {
            attackable.setCommandChannelTimer(null);
            attackable.setFirstCommandChannelAttacked(null);
            attackable.setCommandChannelLastAttack(0);
        } else {
            WorldPartition.loop().schedule(this, 10000, TimeUnit.MILLISECONDS); // 10sec
        }
    }
}
