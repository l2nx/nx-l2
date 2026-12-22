/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GetOnVehicle;

/**
 * @version $Revision: 1.1.4.3 $ $Date: 2005/03/27 15:29:30 $
 */
public class RequestGetOnVehicle extends ClientPacket {
    private int boatId;
    private Location pos;

    @Override
    protected void readImpl() {
        boatId = readInt();
        pos = new Location(readInt(), readInt(), readInt());
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (player.isTeleporting()) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        Boat boat;
        if (player.isInBoat()) {
            boat = player.getBoat();
            if ((boat.getObjectId() != boatId) || !boat.isWith(player)) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }
        } else {
            boat = BoatManager.getInstance().getBoat(boatId);
            if ((boat == null) || boat.isMoving() || !player.isInsideRadius3D(boat, 1000)) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }
        }

        player.setInVehiclePosition(pos);
        player.setVehicle(boat);
        player.broadcastPacket(new GetOnVehicle(player.getObjectId(), boat.getObjectId(), pos));
        player.setXYZ(boat.getX(), boat.getY(), boat.getZ());
        player.revalidateZone(true);
    }
}
