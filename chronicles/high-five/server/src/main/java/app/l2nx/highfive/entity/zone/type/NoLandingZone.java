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
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * A no landing zone
 * @author durgus
 */
@SingleWriter
public class NoLandingZone extends ZoneType {
    private int dismountDelay = 5;

    public NoLandingZone(int id) {
        super(id);
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equals("dismountDelay")) {
            dismountDelay = Integer.parseInt(value);
        } else {
            super.setParameter(name, value);
        }
    }

    @Override
    protected void onEnter(Creature creature) {
        if (creature.isPlayer()) {
            creature.setInsideZone(ZoneId.NO_LANDING, true);

            final Player player = creature.controller();

            if (player.isGM()) {
                player.sendMessage("You have entered a no-landing zone. Dismount restrictions are ignored for GMs.");
                return;
            }

            if (player.getMountType() == MountType.WYVERN) {
                player.sendPacket(
                        SystemMessageId
                                .THIS_AREA_CANNOT_BE_ENTERED_WHILE_MOUNTED_ATOP_OF_A_WYVERN_YOU_WILL_BE_DISMOUNTED_FROM_YOUR_WYVERN_IF_YOU_DO_NOT_LEAVE);
                player.enteredNoLanding(dismountDelay);
            }
        }
    }

    @Override
    protected void onExit(Creature creature) {
        if (creature.isPlayer()) {
            creature.setInsideZone(ZoneId.NO_LANDING, false);

            final Player player = creature.controller();
            if (player.getMountType() == MountType.WYVERN) {
                player.exitedNoLanding();
            }
        }
    }
}
