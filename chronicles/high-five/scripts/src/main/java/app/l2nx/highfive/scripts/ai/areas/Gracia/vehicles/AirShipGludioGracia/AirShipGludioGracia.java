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
package app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles.AirShipGludioGracia;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles.AirshipBoarding;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.TimetableStep;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * @author DS
 */
@RequiredArgsConstructor
public final class AirShipGludioGracia implements Script {
    private static final int GLUDIO_CONTROLLER = 32607;
    private static final int GRACIA_CONTROLLER = 32609;
    private static final int CONTROLLER_STANDS_WITHIN = 600;
    /** Of a controller, for whoever talks to it. */
    private static final int SHIP_LIES_WITHIN = 1_000;

    private static final int GLUDIO_DOCK = 10;
    private static final int GRACIA_DOCK = 11;

    private static final Location GLUDIO_ASHORE = new Location(-149379, 255246, -80);
    private static final Location GRACIA_ASHORE = new Location(-186563, 243590, 2608);

    private static final Duration IN_THE_DOCK = Duration.ofMinutes(1);
    private static final Duration IN_THE_WARPGATE = Duration.ofSeconds(5);

    /** The speed of a point the ship comes to by a teleport; what follows it is the heading there. */
    private static final int TELEPORT = 0;

    private static final VehiclePathPoint[] GLUDIO_TO_WARPGATE = {
        new VehiclePathPoint(-151202, 252556, 231),
        new VehiclePathPoint(-160403, 256144, 222),
        new VehiclePathPoint(-167874, 256731, -509, TELEPORT, 41035)
    };

    private static final VehiclePathPoint[] WARPGATE_TO_GRACIA = {
        new VehiclePathPoint(-169763, 254815, 282),
        new VehiclePathPoint(-171822, 250061, 425),
        new VehiclePathPoint(-172595, 247737, 398),
        new VehiclePathPoint(-174538, 246185, 39),
        new VehiclePathPoint(-179440, 243651, 1337),
        new VehiclePathPoint(-182601, 243957, 2739),
        new VehiclePathPoint(-184952, 245122, 2694),
        new VehiclePathPoint(-186936, 244563, 2617)
    };

    private static final VehiclePathPoint[] GRACIA_TO_WARPGATE = {
        new VehiclePathPoint(-187801, 244997, 2672),
        new VehiclePathPoint(-188520, 245932, 2465),
        new VehiclePathPoint(-189932, 245243, 1682),
        new VehiclePathPoint(-191192, 242969, 1523),
        new VehiclePathPoint(-190408, 239088, 1706),
        new VehiclePathPoint(-187475, 237113, 2768),
        new VehiclePathPoint(-184673, 238433, 2802),
        new VehiclePathPoint(-184524, 241119, 2816),
        new VehiclePathPoint(-182129, 243385, 2733),
        new VehiclePathPoint(-179440, 243651, 1337),
        new VehiclePathPoint(-174538, 246185, 39),
        new VehiclePathPoint(-172595, 247737, 398),
        new VehiclePathPoint(-171822, 250061, 425),
        new VehiclePathPoint(-169763, 254815, 282),
        new VehiclePathPoint(-168067, 256626, 343),
        new VehiclePathPoint(-157261, 255664, 221, TELEPORT, 64781)
    };

    private static final VehiclePathPoint[] WARPGATE_TO_GLUDIO = {
        new VehiclePathPoint(-153414, 255385, 221),
        new VehiclePathPoint(-149548, 258172, 221),
        new VehiclePathPoint(-146884, 257097, 221),
        new VehiclePathPoint(-146672, 254239, 221),
        new VehiclePathPoint(-147855, 252712, 206),
        new VehiclePathPoint(-149378, 252552, 198)
    };

    private final AirShipManager airships;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GLUDIO_CONTROLLER).firstTalk(GLUDIO_CONTROLLER + ".htm");
        on.npc(GRACIA_CONTROLLER).firstTalk(GRACIA_CONTROLLER + ".htm");
        on.npc(GLUDIO_CONTROLLER, GRACIA_CONTROLLER).link("board", this::board);
        on.whenLoaded(this::sail);
    }

    Vehicle sail() {
        final Vehicle ship = airships.getNewAirShip(-149378, 252552, 198, 33837);
        Passengers.landAt(ship, GLUDIO_ASHORE);
        airships.moor(ship, GLUDIO_DOCK);
        Voyages.keepTimetable(
                ship,
                List.of(
                        depart(
                                NpcStringId
                                        .THE_REGULARLY_SCHEDULED_AIRSHIP_THAT_FLIES_TO_THE_GRACIA_CONTINENT_HAS_DEPARTED,
                                GLUDIO_TO_WARPGATE),
                        passTheWarpgate(GRACIA_ASHORE),
                        flyOn(WARPGATE_TO_GRACIA),
                        arrive(
                                GRACIA_DOCK,
                                NpcStringId
                                        .THE_REGULARLY_SCHEDULED_AIRSHIP_HAS_ARRIVED_IT_WILL_DEPART_FOR_THE_ADEN_CONTINENT_IN_1_MINUTE),
                        depart(
                                NpcStringId
                                        .THE_REGULARLY_SCHEDULED_AIRSHIP_THAT_FLIES_TO_THE_ADEN_CONTINENT_HAS_DEPARTED,
                                GRACIA_TO_WARPGATE),
                        passTheWarpgate(GLUDIO_ASHORE),
                        flyOn(WARPGATE_TO_GLUDIO),
                        arrive(
                                GLUDIO_DOCK,
                                NpcStringId
                                        .THE_REGULARLY_SCHEDULED_AIRSHIP_HAS_ARRIVED_IT_WILL_DEPART_FOR_THE_GRACIA_CONTINENT_IN_1_MINUTE)),
                IN_THE_DOCK);
        return ship;
    }

    private TimetableStep depart(NpcStringId line, VehiclePathPoint[] way) {
        return (ship, _) -> {
            shoutBeside(ship, line);
            airships.castOff(ship);
            Voyages.follow(ship, way);
            return true;
        };
    }

    private static TimetableStep passTheWarpgate(Location ashoreBehindIt) {
        final TimetableStep pass = (ship, _) -> {
            Passengers.landAt(ship, ashoreBehindIt);
            return true;
        };
        return pass.thenAfter(IN_THE_WARPGATE);
    }

    private static TimetableStep flyOn(VehiclePathPoint[] way) {
        return (ship, _) -> {
            Voyages.follow(ship, way);
            return true;
        };
    }

    private TimetableStep arrive(int dock, NpcStringId line) {
        final TimetableStep arrive = (ship, _) -> {
            shoutBeside(ship, line);
            airships.moor(ship, dock);
            Passengers.putAllAshore(ship, () -> {});
            return true;
        };
        return arrive.thenAfter(IN_THE_DOCK);
    }

    private void shoutBeside(Vehicle ship, NpcStringId line) {
        World.forFirstVisibleObjectInRange(
                ship,
                Npc.class,
                CONTROLLER_STANDS_WITHIN,
                npc -> (npc.getId() == GLUDIO_CONTROLLER) || (npc.getId() == GRACIA_CONTROLLER),
                controller -> speech.shout(controller, line));
    }

    private void board(Click click) {
        final Player player = click.player();
        AirshipBoarding.refusal(player)
                .ifPresentOrElse(
                        player::tell,
                        () -> World.forFirstVisibleObjectInRange(
                                click.npc(),
                                Vehicle.class,
                                SHIP_LIES_WITHIN,
                                ship -> (ship.getDockId() == GLUDIO_DOCK) || (ship.getDockId() == GRACIA_DOCK),
                                ship -> Passengers.board(ship, player)));
    }
}
