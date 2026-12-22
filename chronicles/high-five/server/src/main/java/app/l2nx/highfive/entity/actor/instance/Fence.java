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
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.FenceShown;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * @author HorridoJoho
 */
@SingleWriter
public class Fence extends WorldObject {
    private final int xMin;

    private final int xMax;

    private final int yMin;

    private final int yMax;

    private final String name;

    private final int width;

    private final int length;

    private FenceState state;

    private int[] heightFences;

    public Fence(int x, int y, String name, int width, int length, int height, FenceState state) {
        super(IdManager.getInstance().getNextId());

        xMin = x - (width / 2);
        xMax = x + (width / 2);
        yMin = y - (length / 2);
        yMax = y + (length / 2);
        this.name = name;
        this.width = width;
        this.length = length;
        this.state = state;
        if (height > 1) {
            heightFences = new int[height - 1];
            for (int i = 0; i < heightFences.length; i++) {
                heightFences[i] = IdManager.getInstance().getNextId();
            }
        }
    }

    public int getXMin() {
        WorldPartition.assertOwner();
        return xMin;
    }

    public int getXMax() {
        WorldPartition.assertOwner();
        return xMax;
    }

    public int getYMin() {
        WorldPartition.assertOwner();
        return yMin;
    }

    public int getYMax() {
        WorldPartition.assertOwner();
        return yMax;
    }

    @Override
    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public int getWidth() {
        WorldPartition.assertOwner();
        return width;
    }

    public int getLength() {
        WorldPartition.assertOwner();
        return length;
    }

    public FenceState getState() {
        WorldPartition.assertOwner();
        return state;
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return getObjectId();
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        final List<Integer> handles = new ArrayList<>();
        handles.add(getObjectId());
        if (heightFences != null) {
            Arrays.stream(heightFences).forEach(handles::add);
        }
        player.getPort()
                .emit(FenceShown.builder()
                        .handles(handles)
                        .state(state)
                        .x(getX())
                        .y(getY())
                        .z(getZ())
                        .width(width)
                        .length(length)
                        .build());
    }

    @Override
    protected void sendDespawn(Consumer<Consumer<ClientPort>> viewers) {
        super.sendDespawn(viewers);
        if (heightFences != null) {
            for (int objId : heightFences) {
                Audience.emit(new Despawned(objId), viewers);
            }
        }
    }

    public boolean deleteMe() {
        WorldPartition.assertOwner();
        decayMe();

        FenceData.getInstance().removeFence(this);
        return false;
    }

    public void setState(FenceState type) {
        WorldPartition.assertOwner();
        state = type;
        broadcastInfo();
    }

    @Override
    public boolean isFence() {
        WorldPartition.assertOwner();
        return true;
    }
}
