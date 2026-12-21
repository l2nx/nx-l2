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
package app.l2nx.highfive.entity.actor.tasks.cubics;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * Cubic disappear task.
 * @author Zoey76
 */
@SingleWriter
public class CubicDisappear implements Runnable {
    private final Cubic cubic;

    public CubicDisappear(Cubic cubic) {
        this.cubic = cubic;
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (cubic != null) {
            cubic.getOwner().removeCubic(cubic.getId());
            cubic.getOwner().broadcastUserInfo();
        }
    }
}
