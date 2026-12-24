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

    private Vehicle boat;
    private int cycle = 0;
    private int shoutCount = 0;

    private SoundPlayedAt runeSound;
    private SoundPlayedAt primevalSound;

    @Override
    public void onActivate() {
        boat = BoatManager.getInstance().getNewBoat(34381, -37680, -3610, 40785);
        if (boat != null) {
            runeSound = SoundPlayedAt.effectFrom(boat, RUNE_DOCK[0], "itemsound.ship_arrival_departure");
            primevalSound = SoundPlayedAt.effectFrom(boat, PRIMEVAL_DOCK, "itemsound.ship_arrival_departure");
            Voyages.keepTimetable(boat, this);
            Voyages.callTimetable(boat, 180000);
            BoatManager.getInstance().holdDock(boat, BoatManager.RUNE_HARBOR);
        }
    }

    @Override
    public void run() {
        try {
            switch (cycle) {
                case 0: {
                    BoatManager.getInstance().releaseDock(boat);
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    PRIMEVAL_DOCK,
                                    MessageKey.THE_FERRY_IS_NOW_DEPARTING_RUNE_HARBOR_FOR_PRIMEVAL_ISLE);
                    BoatManager.getInstance().tell(RUNE_DOCK[0], PRIMEVAL_DOCK, runeSound);
                    Passengers.takeFares(
                            boat,
                            8925,
                            new Location(34513, -38009, -3640),
                            () -> Voyages.follow(boat, RUNE_TO_PRIMEVAL));
                    break;
                }
                case 1: {
                    BoatManager.getInstance()
                            .announce(
                                    PRIMEVAL_DOCK,
                                    RUNE_DOCK[0],
                                    MessageKey.THE_FERRY_HAS_ARRIVED_AT_PRIMEVAL_ISLE,
                                    MessageKey.THE_FERRY_WILL_LEAVE_FOR_RUNE_HARBOR_AFTER_ANCHORING_FOR_THREE_MINUTES);
                    BoatManager.getInstance().tell(PRIMEVAL_DOCK, RUNE_DOCK[0], primevalSound);
                    Voyages.callTimetable(boat, 180000);
                    break;
                }
                case 2: {
                    BoatManager.getInstance()
                            .announce(
                                    PRIMEVAL_DOCK,
                                    RUNE_DOCK[0],
                                    MessageKey.THE_FERRY_IS_NOW_DEPARTING_PRIMEVAL_ISLE_FOR_RUNE_HARBOR);
                    BoatManager.getInstance().tell(PRIMEVAL_DOCK, RUNE_DOCK[0], primevalSound);
                    Passengers.takeFares(
                            boat,
                            8924,
                            new Location(10447, -24982, -3664),
                            () -> Voyages.follow(boat, PRIMEVAL_TO_RUNE));
                    break;
                }
                case 3: {
                    if (BoatManager.getInstance().dockBusy(BoatManager.RUNE_HARBOR)) {
                        if (shoutCount == 0) {
                            BoatManager.getInstance()
                                    .announce(
                                            RUNE_DOCK[0],
                                            PRIMEVAL_DOCK,
                                            MessageKey.THE_FERRY_FROM_PRIMEVAL_ISLE_TO_RUNE_HARBOR_HAS_BEEN_DELAYED);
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
                case 4: {
                    BoatManager.getInstance().holdDock(boat, BoatManager.RUNE_HARBOR);
                    BoatManager.getInstance()
                            .announce(
                                    RUNE_DOCK[0],
                                    PRIMEVAL_DOCK,
                                    MessageKey.WELCOME_TO_RUNE_HARBOR,
                                    MessageKey
                                            .THE_FERRY_WILL_LEAVE_FOR_PRIMEVAL_ISLE_AFTER_ANCHORING_FOR_THREE_MINUTES);
                    BoatManager.getInstance().tell(RUNE_DOCK[0], PRIMEVAL_DOCK, runeSound);
                    Voyages.callTimetable(boat, 180000);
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
