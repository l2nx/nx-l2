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
package app.l2nx.highfive.mechanics.olympiad;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;

/**
 * @author DS, Zoey76
 */
@SingleWriter
public class Participant {
    private final int objectId;
    private Player player;
    private final String name;
    private final int side;
    private final int baseClass;
    private boolean disconnected = false;
    private boolean defaulted = false;
    private final StatSet stats;
    private final String clanName;
    private final int clanId;

    public Participant(Player plr, int olympiadSide) {
        objectId = plr.getObjectId();
        player = plr;
        name = plr.getName();
        side = olympiadSide;
        baseClass = plr.getBaseClass();
        stats = Olympiad.getInstance().getNobleStats(objectId);
        clanName = plr.getClan() != null ? plr.getClan().getName() : null;
        clanId = plr.getClanId();
    }

    public Participant(int objId, int olympiadSide) {
        objectId = objId;
        player = null;
        name = "-";
        side = olympiadSide;
        baseClass = 0;
        stats = null;
        clanName = null;
        clanId = 0;
    }

    public int getObjectId() {
        WorldPartition.checkOwner();
        return objectId;
    }

    public Player getPlayer() {
        WorldPartition.checkOwner();
        return player;
    }

    public void setPlayer(Player player) {
        WorldPartition.checkOwner();
        this.player = player;
    }

    public String getName() {
        WorldPartition.checkOwner();
        return name;
    }

    public int getSide() {
        WorldPartition.checkOwner();
        return side;
    }

    public int getBaseClass() {
        WorldPartition.checkOwner();
        return baseClass;
    }

    public boolean isDisconnected() {
        WorldPartition.checkOwner();
        return disconnected;
    }

    public void setDisconnected(boolean disconnected) {
        WorldPartition.checkOwner();
        this.disconnected = disconnected;
    }

    public boolean isDefaulted() {
        WorldPartition.checkOwner();
        return defaulted;
    }

    public void setDefaulted(boolean defaulted) {
        WorldPartition.checkOwner();
        this.defaulted = defaulted;
    }

    public StatSet getStats() {
        WorldPartition.checkOwner();
        return stats;
    }

    /** {@code null} when the player had no clan. */
    public String getClanName() {
        WorldPartition.checkOwner();
        return clanName;
    }

    public int getClanId() {
        WorldPartition.checkOwner();
        return clanId;
    }

    /**
     * Updates the reference to {@link #player}, if it's null or appears off-line.
     * @return {@code true} if after the update the player isn't null, {@code false} otherwise.
     */
    public boolean updatePlayer() {
        WorldPartition.checkOwner();
        if ((player == null) || !player.isOnline()) {
            player = World.getPlayer(objectId);
        }

        return player != null;
    }

    /**
     * @param statName
     * @param increment
     */
    public void updateStat(String statName, int increment) {
        WorldPartition.checkOwner();
        stats.set(statName, Math.max(stats.getInt(statName) + increment, 0));
    }
}
