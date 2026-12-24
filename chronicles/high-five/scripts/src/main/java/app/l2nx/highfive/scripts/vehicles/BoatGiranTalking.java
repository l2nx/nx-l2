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

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import lombok.extern.slf4j.Slf4j;

/**
 * @author DS
 */
@Slf4j
public class BoatGiranTalking extends Script implements Runnable {

    // Time: 868s
    private static final VehiclePathPoint[] GIRAN_TO_TALKING = {
        new VehiclePathPoint(51914, 189023, -3610, 150, 800),
        new VehiclePathPoint(60567, 189789, -3610, 150, 800),
        new VehiclePathPoint(63732, 197457, -3610, 200, 800),
        new VehiclePathPoint(63732, 219946, -3610, 250, 800),
        new VehiclePathPoint(62008, 222240, -3610, 250, 1200),
        new VehiclePathPoint(56115, 226791, -3610, 250, 1200),
        new VehiclePathPoint(40384, 226432, -3610, 300, 800),
        new VehiclePathPoint(37760, 226432, -3610, 300, 800),
        new VehiclePathPoint(27153, 226791, -3610, 300, 800),
        new VehiclePathPoint(12672, 227535, -3610, 300, 800),
        new VehiclePathPoint(-1808, 228280, -3610, 300, 800),
        new VehiclePathPoint(-22165, 230542, -3610, 300, 800),
        new VehiclePathPoint(-42523, 235205, -3610, 300, 800),
        new VehiclePathPoint(-68451, 259560, -3610, 250, 800),
        new VehiclePathPoint(-70848, 261696, -3610, 200, 800),
        new VehiclePathPoint(-83344, 261610, -3610, 200, 800),
        new VehiclePathPoint(-88344, 261660, -3610, 180, 800),
        new VehiclePathPoint(-92344, 261660, -3610, 180, 800),
        new VehiclePathPoint(-94242, 261659, -3610, 150, 800)
    };

    private static final VehiclePathPoint[] TALKING_DOCK = {new VehiclePathPoint(-96622, 261660, -3610, 150, 800)};

    // Time: 1398s
    private static final VehiclePathPoint[] TALKING_TO_GIRAN = {
        new VehiclePathPoint(-113925, 261660, -3610, 150, 800),
        new VehiclePathPoint(-126107, 249116, -3610, 180, 800),
        new VehiclePathPoint(-126107, 234499, -3610, 180, 800),
        new VehiclePathPoint(-126107, 219882, -3610, 180, 800),
        new VehiclePathPoint(-109414, 204914, -3610, 180, 800),
        new VehiclePathPoint(-92807, 204914, -3610, 180, 800),
        new VehiclePathPoint(-80425, 216450, -3610, 250, 800),
        new VehiclePathPoint(-68043, 227987, -3610, 250, 800),
        new VehiclePathPoint(-63744, 231168, -3610, 250, 800),
        new VehiclePathPoint(-60844, 231369, -3610, 250, 1800),
        new VehiclePathPoint(-44915, 231369, -3610, 200, 800),
        new VehiclePathPoint(-28986, 231369, -3610, 200, 800),
        new VehiclePathPoint(8233, 207624, -3610, 200, 800),
        new VehiclePathPoint(21470, 201503, -3610, 180, 800),
        new VehiclePathPoint(40058, 195383, -3610, 180, 800),
        new VehiclePathPoint(43022, 193793, -3610, 150, 800),
        new VehiclePathPoint(45986, 192203, -3610, 150, 800),
        new VehiclePathPoint(48950, 190613, -3610, 150, 800)
    };

    private static final VehiclePathPoint GIRAN_DOCK = TALKING_TO_GIRAN[TALKING_TO_GIRAN.length - 1];

    private Vehicle boat;
    private int cycle = 0;
    private int shoutCount = 0;

    private SoundPlayedAt giranSound;
    private SoundPlayedAt talkingSound;

    @Override
    public void onActivate() {
        boat = BoatManager.getInstance().getNewBoat(48950, 190613, -3610, 60800);
        if (boat != null) {
            giranSound = SoundPlayedAt.effectFrom(boat, GIRAN_DOCK, "itemsound.ship_arrival_departure");
            talkingSound = SoundPlayedAt.effectFrom(boat, TALKING_DOCK[0], "itemsound.ship_arrival_departure");
            Voyages.keepTimetable(boat, this);
            Voyages.callTimetable(boat, 180000);
        }
    }

    @Override
    public void run() {
        try {
            switch (cycle) {
                case 0: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey.THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_IN_FIVE_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 1: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey.THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_IN_ONE_MINUTE);
                    Voyages.callTimetable(boat, 40000);
                    break;
                }
                case 2: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey.THE_FERRY_WILL_BE_LEAVING_SOON_FOR_TALKING_ISLAND_HARBOR);
                    Voyages.callTimetable(boat, 20000);
                    break;
                }
                case 3: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey.THE_FERRY_IS_LEAVING_FOR_TALKING_ISLAND_HARBOR,
                                    MessageKey
                                            .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_15_MINUTES);
                    Replication.emit(boat, giranSound);
                    Passengers.takeFares(
                            boat,
                            3946,
                            new Location(46763, 187041, -3451),
                            () -> Voyages.follow(boat, GIRAN_TO_TALKING));
                    Voyages.callTimetable(boat, 250000);
                    break;
                }
                case 4: {
                    BoatManager.getInstance()
                            .announce(
                                    TALKING_DOCK[0],
                                    GIRAN_DOCK,
                                    MessageKey
                                            .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_10_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 5: {
                    BoatManager.getInstance()
                            .announce(
                                    TALKING_DOCK[0],
                                    GIRAN_DOCK,
                                    MessageKey
                                            .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_5_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 6: {
                    BoatManager.getInstance()
                            .announce(
                                    TALKING_DOCK[0],
                                    GIRAN_DOCK,
                                    MessageKey
                                            .THE_FERRY_FROM_GIRAN_HARBOR_WILL_BE_ARRIVING_AT_TALKING_ISLAND_IN_APPROXIMATELY_1_MINUTE);
                    break;
                }
                case 7: {
                    if (BoatManager.getInstance().dockBusy(BoatManager.TALKING_ISLAND)) {
                        if (shoutCount == 0) {
                            BoatManager.getInstance()
                                    .announce(
                                            TALKING_DOCK[0],
                                            GIRAN_DOCK,
                                            MessageKey.THE_FERRY_FROM_GIRAN_HARBOR_TO_TALKING_ISLAND_HAS_BEEN_DELAYED);
                        }

                        shoutCount++;
                        if (shoutCount > 35) {
                            shoutCount = 0;
                        }

                        Voyages.callTimetable(boat, 5000);
                        return;
                    }

                    Voyages.follow(boat, TALKING_DOCK);
                    break;
                }
                case 8: {
                    BoatManager.getInstance().holdDock(boat, BoatManager.TALKING_ISLAND);
                    BoatManager.getInstance()
                            .announce(
                                    TALKING_DOCK[0],
                                    GIRAN_DOCK,
                                    MessageKey.THE_FERRY_HAS_ARRIVED_AT_TALKING_ISLAND_HARBOR,
                                    MessageKey.THE_FERRY_WILL_LEAVE_FOR_GIRAN_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES);
                    Replication.emit(boat, talkingSound);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 9: {
                    BoatManager.getInstance()
                            .announce(
                                    TALKING_DOCK[0],
                                    GIRAN_DOCK,
                                    MessageKey.THE_FERRY_WILL_LEAVE_FOR_GIRAN_HARBOR_IN_FIVE_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 10: {
                    BoatManager.getInstance()
                            .announce(
                                    TALKING_DOCK[0],
                                    GIRAN_DOCK,
                                    MessageKey.THE_FERRY_WILL_LEAVE_FOR_GIRAN_HARBOR_IN_ONE_MINUTE);
                    Voyages.callTimetable(boat, 40000);
                    break;
                }
                case 11: {
                    BoatManager.getInstance()
                            .announce(
                                    TALKING_DOCK[0],
                                    GIRAN_DOCK,
                                    MessageKey.THE_FERRY_WILL_BE_LEAVING_SOON_FOR_GIRAN_HARBOR);
                    Voyages.callTimetable(boat, 20000);
                    break;
                }
                case 12: {
                    BoatManager.getInstance().releaseDock(boat);
                    BoatManager.getInstance()
                            .announce(TALKING_DOCK[0], GIRAN_DOCK, MessageKey.THE_FERRY_IS_LEAVING_FOR_GIRAN_HARBOR);
                    Replication.emit(boat, talkingSound);
                    Passengers.takeFares(
                            boat,
                            3945,
                            new Location(-96777, 258970, -3623),
                            () -> Voyages.follow(boat, TALKING_TO_GIRAN));
                    Voyages.callTimetable(boat, 200000);
                    break;
                }
                case 13: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_20_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 14: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_15_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 15: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_10_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 16: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_5_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 17: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_TALKING_ISLAND_WILL_BE_ARRIVING_AT_GIRAN_HARBOR_IN_APPROXIMATELY_1_MINUTE);
                    break;
                }
                case 18: {
                    BoatManager.getInstance()
                            .announce(
                                    GIRAN_DOCK,
                                    TALKING_DOCK[0],
                                    MessageKey.THE_FERRY_HAS_ARRIVED_AT_GIRAN_HARBOR,
                                    MessageKey
                                            .THE_FERRY_WILL_LEAVE_FOR_TALKING_ISLAND_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES);
                    Replication.emit(boat, giranSound);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
            }

            shoutCount = 0;
            cycle++;
            if (cycle > 18) {
                cycle = 0;
            }
        } catch (Exception e) {
            log.warn(e.getMessage());
        }
    }

    public static void main(String[] args) {
        new BoatGiranTalking();
    }
}
