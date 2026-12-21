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
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneRespawn;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * based on Kerberos work for custom CastleTeleportZone
 * @author Nyaran
 */
@SingleWriter
public class ResidenceTeleportZone extends ZoneRespawn {
    private int residenceId;

    public ResidenceTeleportZone(int id) {
        super(id);
    }

    public int getResidenceId() {
        WorldPartition.assertOwner();
        return residenceId;
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equals("residenceId")) {
            residenceId = Integer.parseInt(value);
        } else {
            super.setParameter(name, value);
        }
    }

    @Override
    protected void onEnter(Creature creature) {
        creature.setInsideZone(ZoneId.NO_SUMMON_FRIEND, true);
    }

    @Override
    protected void onExit(Creature creature) {
        creature.setInsideZone(ZoneId.NO_SUMMON_FRIEND, false);
    }

    @Override
    public void oustAllPlayers() {
        WorldPartition.assertOwner();
        try (Snapshot<Player> players = ScratchBuffers.empty()) {
            collectPlayersInside(players);
            for (Player player : players) {
                if (player.isOnline()) {
                    player.teleToLocation(getSpawnLoc(), 200);
                }
            }
        }
    }
}
