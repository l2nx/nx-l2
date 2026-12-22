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
package app.l2nx.highfive.entity.actor.tasks.npc.trap;

import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.TimeUnit;

/**
 * Trap unsummon task.
 * @author Zoey76
 */
public class TrapUnsummonTask implements Runnable {
    private final Trap trap;

    public TrapUnsummonTask(Trap trap) {
        this.trap = trap;
    }

    @Override
    public void run() {
        // A slow attack speed makes the cast longer than its hit time, and a trap that is gone hits nobody.
        if (trap.isCastingNow()) {
            WorldPartition.loop().schedule(this, 100, TimeUnit.MILLISECONDS);
            return;
        }

        trap.unSummon();
    }
}
