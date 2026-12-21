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
package app.l2nx.highfive.entity.actor.holders.player;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * @author UnAfraid
 */
@SingleWriter
public class TeleportBookmark extends Location {
    private final int id;
    private int icon;
    private String name;
    private String tag;

    public TeleportBookmark(int id, int x, int y, int z, int icon, String tag, String name) {
        super(x, y, z);
        this.id = id;
        this.icon = icon;
        this.name = name;
        this.tag = tag;
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public int getIcon() {
        WorldPartition.assertOwner();
        return icon;
    }

    public void setIcon(int icon) {
        WorldPartition.assertOwner();
        this.icon = icon;
    }

    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public void setName(String name) {
        WorldPartition.assertOwner();
        this.name = name;
    }

    public String getTag() {
        WorldPartition.assertOwner();
        return tag;
    }

    public void setTag(String tag) {
        WorldPartition.assertOwner();
        this.tag = tag;
    }

    @Override
    public int getX() {
        WorldPartition.assertOwner();
        return super.getX();
    }

    @Override
    public int getY() {
        WorldPartition.assertOwner();
        return super.getY();
    }

    @Override
    public int getZ() {
        WorldPartition.assertOwner();
        return super.getZ();
    }

    @Override
    public int getHeading() {
        WorldPartition.assertOwner();
        return super.getHeading();
    }

    @Override
    public int getInstanceId() {
        WorldPartition.assertOwner();
        return super.getInstanceId();
    }

    @Override
    public IPositionable getLocation() {
        WorldPartition.assertOwner();
        return super.getLocation();
    }

    @Override
    public Location clone() {
        WorldPartition.assertOwner();
        return super.clone();
    }

    @Override
    public void setXYZ(int x, int y, int z) {
        WorldPartition.assertOwner();
        super.setXYZ(x, y, z);
    }

    @Override
    public void setXYZ(ILocational loc) {
        WorldPartition.assertOwner();
        super.setXYZ(loc);
    }

    @Override
    public void setHeading(int heading) {
        WorldPartition.assertOwner();
        super.setHeading(heading);
    }

    @Override
    public void setInstanceId(int instanceId) {
        WorldPartition.assertOwner();
        super.setInstanceId(instanceId);
    }

    @Override
    public void setLocation(Location loc) {
        WorldPartition.assertOwner();
        super.setLocation(loc);
    }
}
