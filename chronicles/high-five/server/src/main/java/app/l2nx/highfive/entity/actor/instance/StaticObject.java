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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.view.TownMapShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.view.StaticObjectShown;

/**
 * @author godson
 */
@SingleWriter
public final class StaticObject extends WorldObject {
    public static final int INTERACTION_DISTANCE = 150;

    private final int id;

    private int meshIndex = 0;

    private int type = -1; // 0 map signs, 1 throne, 2 arena signs
    private TownMapShown map;

    public StaticObject(int staticId) {
        super(IdManager.getInstance().getNextId());
        setInstanceType(InstanceType.StaticObject);
        id = staticId;
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public int getMeshIndex() {
        WorldPartition.assertOwner();
        return meshIndex;
    }

    public int getType() {
        WorldPartition.assertOwner();
        return type;
    }

    public void setType(int type) {
        WorldPartition.assertOwner();
        this.type = type;
    }

    public TownMapShown getMap() {
        WorldPartition.assertOwner();
        return map;
    }

    public void setMap(String texture, int x, int y) {
        WorldPartition.assertOwner();
        map = TownMapShown.builder().texture("town_map." + texture).x(x).y(y).build();
    }

    /** 0 = default textures, 1 = alternate textures. */
    public void setMeshIndex(int meshIndex) {
        WorldPartition.assertOwner();
        this.meshIndex = meshIndex;
        Audience.emit(shown(), this::forEachViewerPort);
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        player.getPort().emit(shown());
    }

    private StaticObjectShown shown() {
        return StaticObjectShown.builder()
                .handle(getObjectId())
                .staticId(id)
                .meshIndex(meshIndex)
                .build();
    }
}
