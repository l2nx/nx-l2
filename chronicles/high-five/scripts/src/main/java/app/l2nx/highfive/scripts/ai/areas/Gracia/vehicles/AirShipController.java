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
package app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.DockKeeper;
import app.l2nx.highfive.vehicle.Helms;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class AirShipController extends Script implements DockKeeper {
    protected class DecayTask implements Runnable {
        @Override
        public void run() {
            if (dockedShip != null) {
                AirShipManager.getInstance().putAway(dockedShip);
            }
        }
    }

    protected class DepartTask implements Runnable {
        @Override
        public void run() {
            if ((dockedShip != null) && dockedShip.isInDock() && !dockedShip.isMoving()) {
                if (departPath != null) {
                    Voyages.follow(dockedShip, departPath);
                } else {
                    AirShipManager.getInstance().putAway(dockedShip);
                }
            }
        }
    }

    protected int dockZone = 0;
    protected int shipSpawnX = 0;
    protected int shipSpawnY = 0;

    protected int shipSpawnZ = 0;

    protected int shipHeading = 0;
    protected Location oustLoc = null;
    protected int locationId = 0;

    protected VehiclePathPoint[] arrivalPath = null;
    protected VehiclePathPoint[] departPath = null;

    protected VehiclePathPoint[][] teleportsTable = null;

    protected int[] fuelTable = null;

    protected Movie movie = null;

    protected Vehicle dockedShip = null;
    private final Runnable decayTask = new DecayTask();

    private final Runnable departTask = new DepartTask();

    private ScheduledFuture<?> departSchedule = null;

    private static final int DEPART_INTERVAL = 300000; // 5 min
    private static final int LICENSE = 13559;

    private static final int STARSTONE = 13277;
    private static final int SUMMON_COST = 5;

    private static final MessageShown SM_NEED_MORE = MessageShown.builder(
                    MessageKey.AN_AIRSHIP_CANNOT_BE_SUMMONED_BECAUSE_YOU_DON_T_HAVE_ENOUGH_S1)
            .item(STARSTONE)
            .build();

    public AirShipController() {}

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if ("summon".equalsIgnoreCase(event)) {
            if (dockedShip != null) {
                if (Helms.isOwner(dockedShip, player)) {
                    player.tell(MessageKey.THE_CLAN_OWNED_AIRSHIP_ALREADY_EXISTS);
                }

                return null;
            }

            if (!AirShipManager.getInstance().isFree(dockZone)) {
                player.tell(MessageKey.ANOTHER_AIRSHIP_HAS_ALREADY_BEEN_SUMMONED_PLEASE_TRY_AGAIN_LATER);
                return null;
            }

            if (!player.hasAccess(ClanAccess.ACCESS_AIRSHIP)) {
                player.tell(MessageKey.AIRSHIP_SUMMON_LICENSE_REGISTRATION_CAN_ONLY_BE_DONE_BY_THE_CLAN_LEADER);
                return null;
            }

            final int ownerId = player.getClanId();
            if (!AirShipManager.getInstance().hasAirShipLicense(ownerId)) {
                player.tell(
                        MessageKey
                                .AN_AIRSHIP_CANNOT_BE_SUMMONED_BECAUSE_EITHER_YOU_HAVE_NOT_REGISTERED_YOUR_AIRSHIP_LICENSE_OR_THE_AIRSHIP_HAS_NOT_YET_BEEN_SUMMONED);
                return null;
            }

            if (AirShipManager.getInstance().hasAirShip(ownerId)) {
                player.tell(MessageKey.YOUR_CLAN_S_AIRSHIP_IS_ALREADY_BEING_USED_BY_ANOTHER_CLAN_MEMBER);
                return null;
            }

            if (!AirShipManager.getInstance().isSummonPaid(ownerId)
                    && !WorldPartition.writeBehind().move(() -> paySummon(player, npc))) {
                player.tell(SM_NEED_MORE);
                return null;
            }

            final Vehicle ship = AirShipManager.getInstance()
                    .getNewAirShip(shipSpawnX, shipSpawnY, shipSpawnZ, shipHeading, ownerId);
            if (ship != null) {
                AirShipManager.getInstance().expect(dockZone, ship);
                if (arrivalPath != null) {
                    Voyages.follow(ship, arrivalPath);
                }

                npc.say(
                        ChatType.NPC_SHOUT,
                        NpcStringId.THE_AIRSHIP_HAS_BEEN_SUMMONED_IT_WILL_AUTOMATICALLY_DEPART_IN_5_MINUTES);
            }

            return null;
        } else if ("board".equalsIgnoreCase(event)) {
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
            } else if (player.isFlyingMounted()) {
                player.tell(MessageKey.YOU_CANNOT_BOARD_BECAUSE_YOU_DO_NOT_MEET_THE_REQUIREMENTS);
                return null;
            }

            if (dockedShip != null) {
                Passengers.board(dockedShip, player);
            }

            return null;
        } else if ("register".equalsIgnoreCase(event)) {
            if ((player.getClan() == null) || (player.getClan().getLevel() < 5)) {
                player.tell(MessageKey.IN_ORDER_TO_ACQUIRE_AN_AIRSHIP_THE_CLAN_S_LEVEL_MUST_BE_LEVEL_5_OR_HIGHER);
                return null;
            }

            if (!player.isClanLeader()) {
                player.tell(MessageKey.AIRSHIP_SUMMON_LICENSE_REGISTRATION_CAN_ONLY_BE_DONE_BY_THE_CLAN_LEADER);
                return null;
            }

            final int ownerId = player.getClanId();
            if (AirShipManager.getInstance().hasAirShipLicense(ownerId)) {
                player.tell(MessageKey.THE_AIRSHIP_SUMMON_LICENSE_HAS_ALREADY_BEEN_ACQUIRED);
                return null;
            }

            if (!WorldPartition.writeBehind().move(() -> register(player, npc))) {
                player.tell(SM_NEED_MORE);
                return null;
            }

            player.tell(MessageKey.THE_AIRSHIP_SUMMON_LICENSE_HAS_BEEN_ENTERED_YOUR_CLAN_CAN_NOW_SUMMON_THE_AIRSHIP);
            return null;
        } else {
            return event;
        }
    }

    /** One move: the summon is paid in the commit that takes the stones. */
    private static boolean paySummon(Player player, Npc npc) {
        if (!Items.chargeAll(ItemProcessType.FEE, player, List.of(new ItemHolder(STARSTONE, SUMMON_COST)), npc)) {
            return false;
        }
        AirShipManager.getInstance().summonPaid(player.getClanId());
        return true;
    }

    /** One move: the clan has the airship in the commit that takes the licence. */
    private static boolean register(Player leader, Npc npc) {
        if (!Items.chargeAll(ItemProcessType.FEE, leader, List.of(new ItemHolder(LICENSE, 1)), npc)) {
            return false;
        }
        AirShipManager.getInstance().registerLicense(leader.getClanId());
        return true;
    }

    @Override
    public void arrived(Vehicle airship) {
        if (dockedShip == null) {
            dockedShip = airship;
            dockedShip.setInDock(dockZone);
            dockedShip.setOustLoc(oustLoc);

            // Ship is not empty - display movie to passengers and dock
            if (!dockedShip.isEmpty()) {
                if (movie != null) {
                    playMovie(dockedShip.getPassengers(), movie);
                }

                WorldPartition.loop().schedule(decayTask, 1000, TimeUnit.MILLISECONDS);
            } else {
                departSchedule = WorldPartition.loop().schedule(departTask, DEPART_INTERVAL, TimeUnit.MILLISECONDS);
            }
        }
    }

    @Override
    public void left(Vehicle airship) {
        if (departSchedule != null) {
            departSchedule.cancel(false);
            departSchedule = null;
        }

        airship.setInDock(0);
        dockedShip = null;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return npc.getId() + ".htm";
    }

    protected void validityCheck() {
        final ScriptZone zone = ZoneManager.getInstance().getZoneById(dockZone, ScriptZone.class);
        if (zone == null) {
            log.warn("{}: Invalid zone {}, controller disabled", getName(), dockZone);
            return;
        }

        VehiclePathPoint p;
        if (arrivalPath != null) {
            if (arrivalPath.length == 0) {
                log.warn("{}: Zero arrival path length.", getName());
                arrivalPath = null;
            } else {
                p = arrivalPath[arrivalPath.length - 1];
                if (!zone.isInsideZone(p.getLocation())) {
                    log.warn(
                            "{}: Arrival path finish point ({},{},{}) not in zone {}",
                            getName(),
                            p.getX(),
                            p.getY(),
                            p.getZ(),
                            dockZone);
                    arrivalPath = null;
                }
            }
        }

        if ((arrivalPath == null)
                && !ZoneManager.getInstance()
                        .getZoneById(dockZone, ScriptZone.class)
                        .isInsideZone(shipSpawnX, shipSpawnY, shipSpawnZ)) {
            log.warn(
                    "{}: Arrival path is null and spawn point not in zone {}, controller disabled",
                    getName(),
                    dockZone);
            return;
        }

        AirShipManager.getInstance().registerDock(dockZone, this);

        if (departPath != null) {
            if (departPath.length == 0) {
                log.warn("{}: Zero depart path length.", getName());
                departPath = null;
            } else {
                p = departPath[departPath.length - 1];
                if (zone.isInsideZone(p.getLocation())) {
                    log.warn(
                            "{}: Departure path finish point ({},{},{}) in zone {}",
                            getName(),
                            p.getX(),
                            p.getY(),
                            p.getZ(),
                            dockZone);
                    departPath = null;
                }
            }
        }

        if (teleportsTable != null) {
            if (fuelTable == null) {
                log.warn("{}: Fuel consumption not defined.", getName());
            } else {
                if (teleportsTable.length != fuelTable.length) {
                    log.warn("{}: Fuel consumption not match teleport list.", getName());
                } else {
                    AirShipManager.getInstance()
                            .registerAirShipTeleportList(dockZone, locationId, teleportsTable, fuelTable);
                }
            }
        }
    }
}
