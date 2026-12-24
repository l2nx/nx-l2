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
public class BoatGludinRune extends Script implements Runnable {

    // Time: 1151s
    private static final VehiclePathPoint[] GLUDIN_TO_RUNE = {
        new VehiclePathPoint(-95686, 155514, -3610, 150, 800),
        new VehiclePathPoint(-98112, 159040, -3610, 150, 800),
        new VehiclePathPoint(-104192, 160608, -3610, 200, 1800),
        new VehiclePathPoint(-109952, 159616, -3610, 250, 1800),
        new VehiclePathPoint(-112768, 154784, -3610, 290, 1800),
        new VehiclePathPoint(-114688, 139040, -3610, 290, 1800),
        new VehiclePathPoint(-115232, 134368, -3610, 290, 1800),
        new VehiclePathPoint(-113888, 121696, -3610, 290, 1800),
        new VehiclePathPoint(-107808, 104928, -3610, 290, 1800),
        new VehiclePathPoint(-97152, 75520, -3610, 290, 800),
        new VehiclePathPoint(-85536, 67264, -3610, 290, 1800),
        new VehiclePathPoint(-64640, 55840, -3610, 290, 1800),
        new VehiclePathPoint(-60096, 44672, -3610, 290, 1800),
        new VehiclePathPoint(-52672, 37440, -3610, 290, 1800),
        new VehiclePathPoint(-46144, 33184, -3610, 290, 1800),
        new VehiclePathPoint(-36096, 24928, -3610, 290, 1800),
        new VehiclePathPoint(-33792, 8448, -3610, 290, 1800),
        new VehiclePathPoint(-23776, 3424, -3610, 290, 1000),
        new VehiclePathPoint(-12000, -1760, -3610, 290, 1000),
        new VehiclePathPoint(672, 480, -3610, 290, 1800),
        new VehiclePathPoint(15488, 200, -3610, 290, 1000),
        new VehiclePathPoint(24736, 164, -3610, 290, 1000),
        new VehiclePathPoint(32192, -1156, -3610, 290, 1000),
        new VehiclePathPoint(39200, -8032, -3610, 270, 1000),
        new VehiclePathPoint(44320, -25152, -3610, 270, 1000),
        new VehiclePathPoint(40576, -31616, -3610, 250, 800),
        new VehiclePathPoint(36819, -35315, -3610, 220, 800)
    };

    private static final VehiclePathPoint[] RUNE_DOCK = {new VehiclePathPoint(34381, -37680, -3610, 200, 800)};

    // Time: 967s
    private static final VehiclePathPoint[] RUNE_TO_GLUDIN = {
        new VehiclePathPoint(32750, -39300, -3610, 150, 800),
        new VehiclePathPoint(27440, -39328, -3610, 180, 1000),
        new VehiclePathPoint(21456, -34272, -3610, 200, 1000),
        new VehiclePathPoint(6608, -29520, -3610, 250, 800),
        new VehiclePathPoint(4160, -27828, -3610, 270, 800),
        new VehiclePathPoint(2432, -25472, -3610, 270, 1000),
        new VehiclePathPoint(-8000, -16272, -3610, 220, 1000),
        new VehiclePathPoint(-18976, -9760, -3610, 290, 800),
        new VehiclePathPoint(-23776, 3408, -3610, 290, 800),
        new VehiclePathPoint(-33792, 8432, -3610, 290, 800),
        new VehiclePathPoint(-36096, 24912, -3610, 290, 800),
        new VehiclePathPoint(-46144, 33184, -3610, 290, 800),
        new VehiclePathPoint(-52688, 37440, -3610, 290, 800),
        new VehiclePathPoint(-60096, 44672, -3610, 290, 800),
        new VehiclePathPoint(-64640, 55840, -3610, 290, 800),
        new VehiclePathPoint(-85552, 67248, -3610, 290, 800),
        new VehiclePathPoint(-97168, 85264, -3610, 290, 800),
        new VehiclePathPoint(-107824, 104912, -3610, 290, 800),
        new VehiclePathPoint(-102151, 135704, -3610, 290, 800),
        new VehiclePathPoint(-96686, 140595, -3610, 290, 800),
        new VehiclePathPoint(-95686, 147717, -3610, 250, 800),
        new VehiclePathPoint(-95686, 148218, -3610, 200, 800)
    };

    private static final VehiclePathPoint[] GLUDIN_DOCK = {new VehiclePathPoint(-95686, 150514, -3610, 150, 800)};

    private Vehicle boat;
    private int cycle = 0;
    private int shoutCount = 0;

    private SoundPlayedAt gludinSound;
    private SoundPlayedAt runeSound;

    @Override
    public void onActivate() {
        boat = BoatManager.getInstance().getNewBoat(-95686, 150514, -3610, 16723);
        if (boat != null) {
            gludinSound = SoundPlayedAt.effectFrom(boat, GLUDIN_DOCK[0], "itemsound.ship_arrival_departure");
            runeSound = SoundPlayedAt.effectFrom(boat, RUNE_DOCK[0], "itemsound.ship_arrival_departure");
            Voyages.keepTimetable(boat, this);
            Voyages.callTimetable(boat, 180000);
            BoatManager.getInstance().holdDock(boat, BoatManager.GLUDIN_HARBOR);
        }
    }

    @Override
    public void run() {
        try {
            switch (cycle) {
                case 0: {
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey.DEPARTURE_FOR_RUNE_HARBOR_WILL_TAKE_PLACE_IN_FIVE_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 1: {
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey.DEPARTURE_FOR_RUNE_HARBOR_WILL_TAKE_PLACE_IN_ONE_MINUTE);
                    Voyages.callTimetable(boat, 40000);
                    break;
                }
                case 2: {
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey.MAKE_HASTE_WE_WILL_BE_DEPARTING_FOR_GLUDIN_HARBOR_SHORTLY_2);
                    Voyages.callTimetable(boat, 20000);
                    break;
                }
                case 3: {
                    BoatManager.getInstance().releaseDock(boat);
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey.WE_ARE_NOW_DEPARTING_FOR_GLUDIN_HARBOR_HOLD_ON_AND_ENJOY_THE_RIDE);
                    Replication.emit(boat, gludinSound);
                    Passengers.takeFares(
                            boat,
                            7905,
                            new Location(-90015, 150422, -3610),
                            () -> Voyages.follow(boat, GLUDIN_TO_RUNE));
                    Voyages.callTimetable(boat, 250000);
                    break;
                }
                case 4: {
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_15_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 5: {
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_10_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 6: {
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_5_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 7: {
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_GLUDIN_HARBOR_WILL_BE_ARRIVING_AT_RUNE_HARBOR_IN_APPROXIMATELY_1_MINUTE);
                    break;
                }
                case 8: {
                    if (BoatManager.getInstance().dockBusy(BoatManager.RUNE_HARBOR)) {
                        if (shoutCount == 0) {
                            BoatManager.getInstance()
                                    .announce(
                                            RUNE_DOCK[0],
                                            GLUDIN_DOCK[0],
                                            MessageKey.THE_FERRY_FROM_GLUDIN_HARBOR_TO_RUNE_HARBOR_HAS_BEEN_DELAYED);
                        }

                        shoutCount++;
                        if (shoutCount > 35) {
                            shoutCount = 0;
                        }

                        Voyages.callTimetable(boat, 5000);
                        return;
                    }

                    Voyages.follow(boat, RUNE_DOCK);
                    break;
                }
                case 9: {
                    BoatManager.getInstance().holdDock(boat, BoatManager.RUNE_HARBOR);
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey.WELCOME_TO_RUNE_HARBOR,
                                    MessageKey.THE_FERRY_WILL_LEAVE_FOR_GLUDIN_HARBOR_AFTER_ANCHORING_FOR_TEN_MINUTES);
                    Replication.emit(boat, runeSound);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 10: {
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey.DEPARTURE_FOR_GLUDIN_HARBOR_WILL_TAKE_PLACE_IN_FIVE_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 11: {
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey.DEPARTURE_FOR_GLUDIN_HARBOR_WILL_TAKE_PLACE_IN_ONE_MINUTE);
                    Voyages.callTimetable(boat, 40000);
                    break;
                }
                case 12: {
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey.MAKE_HASTE_WE_WILL_BE_DEPARTING_FOR_GLUDIN_HARBOR_SHORTLY);
                    Voyages.callTimetable(boat, 20000);
                    break;
                }
                case 13: {
                    BoatManager.getInstance().releaseDock(boat);
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    GLUDIN_DOCK[0],
                                    MessageKey.WE_ARE_NOW_DEPARTING_FOR_GLUDIN_HARBOR_HOLD_ON_AND_ENJOY_THE_RIDE);
                    Replication.emit(boat, runeSound);
                    Passengers.takeFares(
                            boat, 7904, new Location(34513, -38009, -3640), () -> Voyages.follow(boat, RUNE_TO_GLUDIN));
                    Voyages.callTimetable(boat, 60000);
                    break;
                }
                case 14: {
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_15_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 15: {
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_10_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 16: {
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_5_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 17: {
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey
                                            .THE_FERRY_FROM_RUNE_HARBOR_WILL_BE_ARRIVING_AT_GLUDIN_HARBOR_IN_APPROXIMATELY_1_MINUTE);
                    break;
                }
                case 18: {
                    if (BoatManager.getInstance().dockBusy(BoatManager.GLUDIN_HARBOR)) {
                        if (shoutCount == 0) {
                            BoatManager.getInstance()
                                    .announce(
                                            GLUDIN_DOCK[0],
                                            RUNE_DOCK[0],
                                            MessageKey.THE_FERRY_FROM_RUNE_HARBOR_TO_GLUDIN_HARBOR_HAS_BEEN_DELAYED);
                        }

                        shoutCount++;
                        if (shoutCount > 35) {
                            shoutCount = 0;
                        }

                        Voyages.callTimetable(boat, 5000);
                        return;
                    }

                    Voyages.follow(boat, GLUDIN_DOCK);
                    break;
                }
                case 19: {
                    BoatManager.getInstance().holdDock(boat, BoatManager.GLUDIN_HARBOR);
                    BoatManager.getInstance()
                            .announce(
                                    GLUDIN_DOCK[0],
                                    RUNE_DOCK[0],
                                    MessageKey.THE_FERRY_HAS_ARRIVED_AT_GLUDIN_HARBOR,
                                    MessageKey
                                            .DEPARTURE_FOR_RUNE_HARBOR_WILL_TAKE_PLACE_AFTER_ANCHORING_FOR_TEN_MINUTES);
                    Replication.emit(boat, gludinSound);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
            }

            shoutCount = 0;
            cycle++;
            if (cycle > 19) {
                cycle = 0;
            }
        } catch (Exception e) {
            log.warn(e.getMessage());
        }
    }

    public static void main(String[] args) {
        new BoatGludinRune();
    }
}
