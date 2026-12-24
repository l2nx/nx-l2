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
package app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles.AirShipGludioGracia;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import lombok.extern.slf4j.Slf4j;

/**
 * @author DS
 */
@Slf4j
public class AirShipGludioGracia extends Script implements Runnable {
    private static final int[] CONTROLLERS = {32607, 32609};

    private static final int GLUDIO_DOCK_ID = 10;
    private static final int GRACIA_DOCK_ID = 11;

    private static final Location OUST_GLUDIO = new Location(-149379, 255246, -80);
    private static final Location OUST_GRACIA = new Location(-186563, 243590, 2608);

    private static final VehiclePathPoint[] GLUDIO_TO_WARPGATE = {
        new VehiclePathPoint(-151202, 252556, 231),
        new VehiclePathPoint(-160403, 256144, 222),
        new VehiclePathPoint(-167874, 256731, -509, 0, 41035)
        // teleport: x,y,z,speed=0,heading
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
        new VehiclePathPoint(-157261, 255664, 221, 0, 64781)
        // teleport: x,y,z,speed=0,heading
    };

    private static final VehiclePathPoint[] WARPGATE_TO_GLUDIO = {
        new VehiclePathPoint(-153414, 255385, 221),
        new VehiclePathPoint(-149548, 258172, 221),
        new VehiclePathPoint(-146884, 257097, 221),
        new VehiclePathPoint(-146672, 254239, 221),
        new VehiclePathPoint(-147855, 252712, 206),
        new VehiclePathPoint(-149378, 252552, 198)
    };

    private Vehicle ship;
    private int cycle = 0;

    private boolean foundAtcGludio = false;
    private Npc atcGludio = null;
    private boolean foundAtcGracia = false;
    private Npc atcGracia = null;

    public AirShipGludioGracia() {
        addStartNpc(CONTROLLERS);
        addFirstTalkId(CONTROLLERS);
        addTalkId(CONTROLLERS);
    }

    @Override
    public void onActivate() {
        ship = AirShipManager.getInstance().getNewAirShip(-149378, 252552, 198, 33837);
        ship.setOustLoc(OUST_GLUDIO);
        ship.setInDock(GLUDIO_DOCK_ID);
        Voyages.keepTimetable(ship, this);
        Voyages.callTimetable(ship, 60000);
    }

    private void broadcastInGludio(NpcStringId npcString) {
        if (!foundAtcGludio) {
            foundAtcGludio = true;
            atcGludio = findController();
        }

        if (atcGludio != null) {
            atcGludio.say(ChatType.NPC_SHOUT, npcString);
        }
    }

    private void broadcastInGracia(NpcStringId npcStringId) {
        if (!foundAtcGracia) {
            foundAtcGracia = true;
            atcGracia = findController();
        }

        if (atcGracia != null) {
            atcGracia.say(ChatType.NPC_SHOUT, npcStringId);
        }
    }

    private Npc findController() {
        // check objects around the ship
        return World.getFirstVisibleObjectInRange(ship, Npc.class, 600, obj -> {
            for (int id : CONTROLLERS) {
                if (obj.getId() == id) {
                    return true;
                }
            }
            return false;
        });
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (Shapes.isTransformed(player)) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_TRANSFORMED);
            return null;
        } else if (player.isParalyzed()) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_PETRIFIED);
            return null;
        } else if (player.isAlikeDead()) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_DEAD);
            return null;
        } else if (Angling.isFishing(player)) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_FISHING);
            return null;
        } else if (player.isInCombat()) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_IN_BATTLE);
            return null;
        } else if (Duels.isInDuel(player)) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_IN_A_DUEL);
            return null;
        } else if (Seats.isSitting(player)) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_SITTING);
            return null;
        } else if (player.isCastingNow()) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_CASTING);
            return null;
        } else if (CursedHolders.isHolder(player)) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHEN_A_CURSED_WEAPON_IS_EQUIPPED);
            return null;
        } else if (CombatFlags.isHeldBy(player)) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_HOLDING_A_FLAG);
            return null;
        } else if (player.hasSummon() || player.isMounted()) {
            player.tell(MessageKey.YOU_CANNOT_BOARD_AN_AIRSHIP_WHILE_A_PET_OR_A_SERVITOR_IS_SUMMONED);
            return null;
        } else if (ship.isInDock() && (World.getFirstVisibleObject(player, Vehicle.class, it -> it == ship) != null)) {
            Passengers.board(ship, player);
        }

        return null;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return npc.getId() + ".htm";
    }

    @Override
    public void run() {
        try {
            switch (cycle) {
                case 0: {
                    broadcastInGludio(
                            NpcStringId
                                    .THE_REGULARLY_SCHEDULED_AIRSHIP_THAT_FLIES_TO_THE_GRACIA_CONTINENT_HAS_DEPARTED);
                    ship.setInDock(0);
                    Voyages.follow(ship, GLUDIO_TO_WARPGATE);
                    break;
                }
                case 1: {
                    // _ship.teleToLocation(-167874, 256731, -509, 41035, false);
                    ship.setOustLoc(OUST_GRACIA);
                    Voyages.callTimetable(ship, 5000);
                    break;
                }
                case 2: {
                    Voyages.follow(ship, WARPGATE_TO_GRACIA);
                    break;
                }
                case 3: {
                    broadcastInGracia(
                            NpcStringId
                                    .THE_REGULARLY_SCHEDULED_AIRSHIP_HAS_ARRIVED_IT_WILL_DEPART_FOR_THE_ADEN_CONTINENT_IN_1_MINUTE);
                    ship.setInDock(GRACIA_DOCK_ID);
                    Passengers.putAllAshore(ship, () -> {});
                    Voyages.callTimetable(ship, 60000);
                    break;
                }
                case 4: {
                    broadcastInGracia(
                            NpcStringId.THE_REGULARLY_SCHEDULED_AIRSHIP_THAT_FLIES_TO_THE_ADEN_CONTINENT_HAS_DEPARTED);
                    ship.setInDock(0);
                    Voyages.follow(ship, GRACIA_TO_WARPGATE);
                    break;
                }
                case 5: {
                    // _ship.teleToLocation(-157261, 255664, 221, 64781, false);
                    ship.setOustLoc(OUST_GLUDIO);
                    Voyages.callTimetable(ship, 5000);
                    break;
                }
                case 6: {
                    Voyages.follow(ship, WARPGATE_TO_GLUDIO);
                    break;
                }
                case 7: {
                    broadcastInGludio(
                            NpcStringId
                                    .THE_REGULARLY_SCHEDULED_AIRSHIP_HAS_ARRIVED_IT_WILL_DEPART_FOR_THE_GRACIA_CONTINENT_IN_1_MINUTE);
                    ship.setInDock(GLUDIO_DOCK_ID);
                    Passengers.putAllAshore(ship, () -> {});
                    Voyages.callTimetable(ship, 60000);
                    break;
                }
            }

            cycle++;
            if (cycle > 7) {
                cycle = 0;
            }
        } catch (Exception e) {
            log.warn(e.toString());
        }
    }
}
