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
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import lombok.extern.slf4j.Slf4j;

/**
 * @author DS
 */
@Slf4j
public class BoatInnadrilTour extends Script implements Runnable {

    // Time: 1867s
    private static final VehiclePathPoint[] TOUR = {
        new VehiclePathPoint(105129, 226240, -3610, 150, 800),
        new VehiclePathPoint(90604, 238797, -3610, 150, 800),
        new VehiclePathPoint(74853, 237943, -3610, 150, 800),
        new VehiclePathPoint(68207, 235399, -3610, 150, 800),
        new VehiclePathPoint(63226, 230487, -3610, 150, 800),
        new VehiclePathPoint(61843, 224797, -3610, 150, 800),
        new VehiclePathPoint(61822, 203066, -3610, 150, 800),
        new VehiclePathPoint(59051, 197685, -3610, 150, 800),
        new VehiclePathPoint(54048, 195298, -3610, 150, 800),
        new VehiclePathPoint(41609, 195687, -3610, 150, 800),
        new VehiclePathPoint(35821, 200284, -3610, 150, 800),
        new VehiclePathPoint(35567, 205265, -3610, 150, 800),
        new VehiclePathPoint(35617, 222471, -3610, 150, 800),
        new VehiclePathPoint(37932, 226588, -3610, 150, 800),
        new VehiclePathPoint(42932, 229394, -3610, 150, 800),
        new VehiclePathPoint(74324, 245231, -3610, 150, 800),
        new VehiclePathPoint(81872, 250314, -3610, 150, 800),
        new VehiclePathPoint(101692, 249882, -3610, 150, 800),
        new VehiclePathPoint(107907, 256073, -3610, 150, 800),
        new VehiclePathPoint(112317, 257133, -3610, 150, 800),
        new VehiclePathPoint(126273, 255313, -3610, 150, 800),
        new VehiclePathPoint(128067, 250961, -3610, 150, 800),
        new VehiclePathPoint(128520, 238249, -3610, 150, 800),
        new VehiclePathPoint(126428, 235072, -3610, 150, 800),
        new VehiclePathPoint(121843, 234656, -3610, 150, 800),
        new VehiclePathPoint(120096, 234268, -3610, 150, 800),
        new VehiclePathPoint(118572, 233046, -3610, 150, 800),
        new VehiclePathPoint(117671, 228951, -3610, 150, 800),
        new VehiclePathPoint(115936, 226540, -3610, 150, 800),
        new VehiclePathPoint(113628, 226240, -3610, 150, 800),
        new VehiclePathPoint(111300, 226240, -3610, 150, 800),
        new VehiclePathPoint(111264, 226240, -3610, 150, 800)
    };

    private static final VehiclePathPoint DOCK = TOUR[TOUR.length - 1];

    private Vehicle boat;
    private int cycle = 0;

    private SoundPlayedAt innadrilSound;

    @Override
    public void onActivate() {
        boat = BoatManager.getInstance().getNewBoat(111264, 226240, -3610, 32768);
        if (boat != null) {
            innadrilSound = SoundPlayedAt.effectFrom(boat, DOCK, "itemsound.ship_arrival_departure");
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
                            .announce(DOCK, DOCK, MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_LEAVE_IN_FIVE_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 1: {
                    BoatManager.getInstance()
                            .announce(DOCK, DOCK, MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_LEAVE_IN_ONE_MINUTE);
                    Voyages.callTimetable(boat, 40000);
                    break;
                }
                case 2: {
                    BoatManager.getInstance()
                            .announce(DOCK, DOCK, MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_BE_LEAVING_SOON);
                    Voyages.callTimetable(boat, 20000);
                    break;
                }
                case 3: {
                    BoatManager.getInstance().announce(DOCK, DOCK, MessageKey.THE_INNADRIL_PLEASURE_BOAT_IS_LEAVING);
                    BoatManager.getInstance().tell(DOCK, DOCK, innadrilSound);
                    Passengers.takeFares(
                            boat, 0, new Location(107092, 219098, -3952), () -> Voyages.follow(boat, TOUR));
                    Voyages.callTimetable(boat, 650000);
                    break;
                }
                case 4: {
                    BoatManager.getInstance()
                            .announce(
                                    DOCK,
                                    DOCK,
                                    MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_20_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 5: {
                    BoatManager.getInstance()
                            .announce(
                                    DOCK,
                                    DOCK,
                                    MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_15_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 6: {
                    BoatManager.getInstance()
                            .announce(
                                    DOCK,
                                    DOCK,
                                    MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_10_MINUTES);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
                case 7: {
                    BoatManager.getInstance()
                            .announce(
                                    DOCK,
                                    DOCK,
                                    MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_5_MINUTES);
                    Voyages.callTimetable(boat, 240000);
                    break;
                }
                case 8: {
                    BoatManager.getInstance()
                            .announce(
                                    DOCK,
                                    DOCK,
                                    MessageKey.THE_INNADRIL_PLEASURE_BOAT_WILL_ARRIVE_IN_APPROXIMATELY_1_MINUTE);
                    break;
                }
                case 9: {
                    BoatManager.getInstance()
                            .announce(
                                    DOCK,
                                    DOCK,
                                    MessageKey.THE_INNADRIL_PLEASURE_BOAT_HAS_ARRIVED_IT_WILL_ANCHOR_FOR_TEN_MINUTES);
                    BoatManager.getInstance().tell(DOCK, DOCK, innadrilSound);
                    Voyages.callTimetable(boat, 300000);
                    break;
                }
            }

            cycle++;
            if (cycle > 9) {
                cycle = 0;
            }
        } catch (Exception e) {
            log.warn(e.getMessage());
        }
    }

    public static void main(String[] args) {
        new BoatInnadrilTour();
    }
}
