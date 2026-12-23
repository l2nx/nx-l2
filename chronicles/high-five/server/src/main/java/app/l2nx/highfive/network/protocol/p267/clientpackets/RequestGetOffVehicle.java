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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GetOffVehicle;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StopMoveInVehicle;
import app.l2nx.highfive.util.PacketLimit;

/**
 * @author Maktakien
 */
public class RequestGetOffVehicle extends ClientPacket {
    private int boatId;
    private int x;
    private int y;
    private int z;

    @Override
    protected void readImpl() {
        boatId = readInt();
        x = readInt();
        y = readInt();
        z = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!player.isInBoat()
                || (player.getBoat().getObjectId() != boatId)
                || player.getBoat().isMoving()
                || !player.isInsideRadius3D(x, y, z, 1000)
                || !player.getBoat().isNear(x, y, z)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final boolean walking = player.isMoving();
        final Location goal =
                new Location(player.getXdestination(), player.getYdestination(), player.getZdestination());
        if (walking) {
            player.stopMove(null);
        }

        player.broadcastPacket(new StopMoveInVehicle(player, boatId));
        player.setVehicle(null);
        player.setInVehiclePosition(null);
        player.tell(ActionCancelled.INSTANCE);
        player.broadcastPacket(new GetOffVehicle(player.getObjectId(), boatId, x, y, z));
        final GeoPoint ashore = Routes.ashore(new GeoPoint(x, y, z));
        player.setXYZ(ashore.x(), ashore.y(), ashore.z());
        player.revalidateZone(true);

        // On board it walked without the geodata, ashore the ground has the say.
        if (walking && (player.getAI().getIntention() == Intention.MOVE_TO)) {
            player.getAI().setIntentionMoveTo(goal);
        } else if (walking) {
            player.getAI().notifyActionThink();
        }
    }
}
