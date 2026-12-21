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
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;

/**
 * @author malyelfik
 */
@SingleWriter
public class TowerSpawn {
    private final int id;
    private final Location location;
    private final List<Integer> zoneList;
    private int upgradeLevel = 0;

    public TowerSpawn(int npcId, Location location) {
        this(npcId, location, null);
    }

    public TowerSpawn(int npcId, Location location, List<Integer> zoneList) {
        this.location = location;
        id = npcId;
        this.zoneList = zoneList == null ? null : List.copyOf(zoneList);
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public Location getLocation() {
        WorldPartition.assertOwner();
        return location;
    }

    /** {@code null} for a control tower, read-only for a flame tower. */
    public List<Integer> getZoneList() {
        WorldPartition.assertOwner();
        return zoneList;
    }

    public int getUpgradeLevel() {
        WorldPartition.assertOwner();
        return upgradeLevel;
    }

    public void setUpgradeLevel(int upgradeLevel) {
        WorldPartition.assertOwner();
        this.upgradeLevel = upgradeLevel;
    }
}
