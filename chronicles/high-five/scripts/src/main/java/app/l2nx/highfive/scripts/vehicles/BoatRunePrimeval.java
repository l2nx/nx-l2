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
package app.l2nx.highfive.scripts.vehicles;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.entity.actor.holders.creature.VehiclePathPoint;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CreatureSay;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PlaySound;
import lombok.extern.slf4j.Slf4j;

/**
 * @author DS
 */
@Slf4j
public class BoatRunePrimeval extends Script implements Runnable {

    // Time: 239s
    private static final VehiclePathPoint[] RUNE_TO_PRIMEVAL = {
        new VehiclePathPoint(32750, -39300, -3610, 180, 800),
        new VehiclePathPoint(27440, -39328, -3610, 250, 1000),
        new VehiclePathPoint(19616, -39360, -3610, 270, 1000),
        new VehiclePathPoint(3840, -38528, -3610, 270, 1000),
        new VehiclePathPoint(1664, -37120, -3610, 270, 1000),
        new VehiclePathPoint(896, -34560, -3610, 180, 1800),
        new VehiclePathPoint(832, -31104, -3610, 180, 180),
        new VehiclePathPoint(2240, -29132, -3610, 150, 1800),
        new VehiclePathPoint(4160, -27828, -3610, 150, 1800),
        new VehiclePathPoint(5888, -27279, -3610, 150, 1800),
        new VehiclePathPoint(7000, -27279, -3610, 150, 1800),
        new VehiclePathPoint(10342, -27279, -3610, 150, 1800)
    };

    // Time: 221s
    private static final VehiclePathPoint[] PRIMEVAL_TO_RUNE = {
        new VehiclePathPoint(15528, -27279, -3610, 180, 800),
        new VehiclePathPoint(22304, -29664, -3610, 290, 800),
        new VehiclePathPoint(33824, -26880, -3610, 290, 800),
        new VehiclePathPoint(38848, -21792, -3610, 240, 1200),
        new VehiclePathPoint(43424, -22080, -3610, 180, 1800),
        new VehiclePathPoint(44320, -25152, -3610, 180, 1800),
        new VehiclePathPoint(40576, -31616, -3610, 250, 800),
        new VehiclePathPoint(36819, -35315, -3610, 220, 800)
    };

    private static final VehiclePathPoint[] RUNE_DOCK = {new VehiclePathPoint(34381, -37680, -3610, 220, 800)};

    private static final VehiclePathPoint PRIMEVAL_DOCK = RUNE_TO_PRIMEVAL[RUNE_TO_PRIMEVAL.length - 1];

    private Boat boat;
    private int cycle = 0;
    private int shoutCount = 0;

    private final CreatureSay ARRIVED_AT_RUNE;
    private final CreatureSay ARRIVED_AT_RUNE_2;
    private final CreatureSay LEAVING_RUNE;
    private final CreatureSay ARRIVED_AT_PRIMEVAL;
    private final CreatureSay ARRIVED_AT_PRIMEVAL_2;
    private final CreatureSay LEAVING_PRIMEVAL;
    private final CreatureSay BUSY_RUNE;

    private PlaySound runeSound;
    private PlaySound primevalSound;

    public BoatRunePrimeval() {

        ARRIVED_AT_RUNE = new CreatureSay(ChatType.BOAT, 801, SystemMessageId.WELCOME_TO_RUNE_HARBOR);
        ARRIVED_AT_RUNE_2 = new CreatureSay(
                ChatType.BOAT,
                801,
                SystemMessageId.THE_FERRY_WILL_LEAVE_FOR_PRIMEVAL_ISLE_AFTER_ANCHORING_FOR_THREE_MINUTES);
        LEAVING_RUNE = new CreatureSay(
                ChatType.BOAT, 801, SystemMessageId.THE_FERRY_IS_NOW_DEPARTING_RUNE_HARBOR_FOR_PRIMEVAL_ISLE);
        ARRIVED_AT_PRIMEVAL =
                new CreatureSay(ChatType.BOAT, 801, SystemMessageId.THE_FERRY_HAS_ARRIVED_AT_PRIMEVAL_ISLE);
        ARRIVED_AT_PRIMEVAL_2 = new CreatureSay(
                ChatType.BOAT,
                801,
                SystemMessageId.THE_FERRY_WILL_LEAVE_FOR_RUNE_HARBOR_AFTER_ANCHORING_FOR_THREE_MINUTES);
        LEAVING_PRIMEVAL = new CreatureSay(
                ChatType.BOAT, 801, SystemMessageId.THE_FERRY_IS_NOW_DEPARTING_PRIMEVAL_ISLE_FOR_RUNE_HARBOR);
        BUSY_RUNE = new CreatureSay(
                ChatType.BOAT, 801, SystemMessageId.THE_FERRY_FROM_PRIMEVAL_ISLE_TO_RUNE_HARBOR_HAS_BEEN_DELAYED);
    }

    @Override
    public void onActivate() {
        boat = BoatManager.getInstance().getNewBoat(5, 34381, -37680, -3610, 40785);
        if (boat != null) {
            runeSound = new PlaySound(
                    0,
                    "itemsound.ship_arrival_departure",
                    1,
                    boat.getObjectId(),
                    RUNE_DOCK[0].getX(),
                    RUNE_DOCK[0].getY(),
                    RUNE_DOCK[0].getZ());
            primevalSound = new PlaySound(
                    0,
                    "itemsound.ship_arrival_departure",
                    1,
                    boat.getObjectId(),
                    PRIMEVAL_DOCK.getX(),
                    PRIMEVAL_DOCK.getY(),
                    PRIMEVAL_DOCK.getZ());
            boat.registerEngine(this);
            boat.runEngine(180000);
            BoatManager.getInstance().holdDock(boat, BoatManager.RUNE_HARBOR);
        }
    }

    @Override
    public void unload(boolean removeFromList) {
        if (boat != null) {
            BoatManager.getInstance().deleteBoat(boat);
            boat = null;
        }

        super.unload(removeFromList);
    }

    @Override
    public void run() {
        try {
            switch (cycle) {
                case 0: {
                    BoatManager.getInstance().releaseDock(boat);
                    BoatManager.getInstance().broadcastPackets(RUNE_DOCK[0], PRIMEVAL_DOCK, LEAVING_RUNE, runeSound);
                    boat.payForRide(8925, 1, 34513, -38009, -3640);
                    boat.executePath(RUNE_TO_PRIMEVAL);
                    break;
                }
                case 1: {
                    BoatManager.getInstance()
                            .broadcastPackets(
                                    PRIMEVAL_DOCK,
                                    RUNE_DOCK[0],
                                    ARRIVED_AT_PRIMEVAL,
                                    ARRIVED_AT_PRIMEVAL_2,
                                    primevalSound);
                    boat.runEngine(180000);
                    break;
                }
                case 2: {
                    BoatManager.getInstance()
                            .broadcastPackets(PRIMEVAL_DOCK, RUNE_DOCK[0], LEAVING_PRIMEVAL, primevalSound);
                    boat.payForRide(8924, 1, 10447, -24982, -3664);
                    boat.executePath(PRIMEVAL_TO_RUNE);
                    break;
                }
                case 3: {
                    if (BoatManager.getInstance().dockBusy(BoatManager.RUNE_HARBOR)) {
                        if (shoutCount == 0) {
                            BoatManager.getInstance().broadcastPacket(RUNE_DOCK[0], PRIMEVAL_DOCK, BUSY_RUNE);
                        }

                        shoutCount++;
                        if (shoutCount > 35) {
                            shoutCount = 0;
                        }

                        boat.runEngine(5000);
                        return;
                    }

                    boat.executePath(RUNE_DOCK);
                    break;
                }
                case 4: {
                    BoatManager.getInstance().holdDock(boat, BoatManager.RUNE_HARBOR);
                    BoatManager.getInstance()
                            .broadcastPackets(
                                    RUNE_DOCK[0], PRIMEVAL_DOCK, ARRIVED_AT_RUNE, ARRIVED_AT_RUNE_2, runeSound);
                    boat.runEngine(180000);
                    break;
                }
            }

            shoutCount = 0;
            cycle++;
            if (cycle > 4) {
                cycle = 0;
            }
        } catch (Exception e) {
            log.warn(e.getMessage());
        }
    }

    public static void main(String[] args) {
        new BoatRunePrimeval();
    }
}
