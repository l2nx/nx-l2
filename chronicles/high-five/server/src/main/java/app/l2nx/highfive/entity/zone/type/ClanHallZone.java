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
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AgitDecoInfo;
import app.l2nx.highfive.partition.WorldPartition;
import lombok.extern.slf4j.Slf4j;

/**
 * A clan hall zone
 * @author durgus
 */
@Slf4j
@SingleWriter
public class ClanHallZone extends ResidenceZone {
    public ClanHallZone(int id) {
        super(id);
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equals("clanHallId")) {
            setResidenceId(Integer.parseInt(value));
            if (ClanHallTable.getInstance().getClanHallById(getResidenceId()) == null) {
                log.warn("Clan hall with id {} does not exist!", getResidenceId());
            }
        } else {
            super.setParameter(name, value);
        }
    }

    @Override
    public int ownerClanId() {
        WorldPartition.assertOwner();
        final ClanHall hall = ClanHallTable.getInstance().getClanHallById(getResidenceId());
        return hall == null ? 0 : hall.getOwnerId();
    }

    @Override
    protected void onEnter(Creature creature) {
        if (!creature.isPlayer()) {
            return;
        }

        creature.setInsideZone(ZoneId.CLAN_HALL, true);
        final AuctionableHall clanHall = ClanHallTable.getInstance().getAuctionableHallById(getResidenceId());
        if (clanHall == null) {
            return;
        }

        creature.sendPacket(new AgitDecoInfo(clanHall));
    }

    @Override
    protected void onExit(Creature creature) {
        if (creature.isPlayer()) {
            creature.setInsideZone(ZoneId.CLAN_HALL, false);
        }
    }
}
