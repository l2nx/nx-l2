/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.vehicle.view.VehicleShown;

/** Who may steer the airship of a clan, and what it burns. */
public final class Helms {
    private static final int HELM_X = 0x16e;
    private static final int HELM_Z = 0x6b;
    private static final int REACH = 50;
    private static final int LOW_FUEL = 40;

    private Helms() {}

    public static boolean isOwner(Vehicle airship, Player player) {
        WorldPartition.assertOwner();
        return player.getClanId() == airship.helm().clanId();
    }

    /** An airship with a timetable has its own captain. */
    public static boolean canBeSteered(Vehicle airship) {
        WorldPartition.assertOwner();
        return (airship.helm() != null)
                && !airship.isInDock()
                && !airship.waitsForPassengers()
                && !airship.voyage().followsAWay();
    }

    /** Each refusal is told but that of a helm somebody holds. */
    public static void take(Vehicle airship, Player player) {
        WorldPartition.assertOwner();
        final Helm helm = airship.helm();
        if ((helm == null) || (helm.captain() != null)) {
            return;
        }

        final MessageKey refusal = refusal(player);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }

        helm.setCaptain(player);
        player.broadcastUserInfo();
        tellChanged(airship);
    }

    /** @return {@code null} when the player may steer */
    private static MessageKey refusal(Player player) {
        final Location deck = Vehicle.deckOf(player);
        if (Math.hypot(Math.hypot(deck.getX() - (double) HELM_X, deck.getY()), deck.getZ() - (double) HELM_Z) > REACH) {
            return MessageKey.YOU_CANNOT_CONTROL_BECAUSE_YOU_ARE_TOO_FAR;
        }
        // TODO: Missing message ID: 2739 Message: You cannot control the helm because you do not meet the requirements.
        if (player.isInCombat()) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_BATTLE;
        }
        if (Seats.isSitting(player)) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_SITTING_POSITION;
        }
        if (player.isParalyzed()) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_YOU_ARE_PETRIFIED;
        }
        if (CursedHolders.isHolder(player)) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_A_CURSED_WEAPON_IS_EQUIPPED;
        }
        if (Angling.isFishing(player)) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_FISHING;
        }
        if (player.isAlikeDead()) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHEN_YOU_ARE_DEAD;
        }
        if (player.isCastingNow()) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_USING_A_SKILL;
        }
        if (Shapes.isTransformed(player)) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_TRANSFORMED;
        }
        if (CombatFlags.isHeldBy(player)) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_HOLDING_A_FLAG;
        }
        if (Duels.isInDuel(player)) {
            return MessageKey.YOU_CANNOT_CONTROL_THE_HELM_WHILE_IN_A_DUEL;
        }
        return null;
    }

    /** For everybody but the captain nothing happens. */
    public static void leave(Player player) {
        WorldPartition.assertOwner();
        if (Helm.isHeldBy(player)) {
            Vehicle.of(player).helm().setCaptain(null);
            tellChanged(Vehicle.of(player));
        }
    }

    /** Tells the passengers when little is left. */
    public static void setFuel(Vehicle airship, int fuel) {
        WorldPartition.assertOwner();
        final Helm helm = airship.helm();
        final boolean had = helm.fuel() > 0;
        helm.setFuel(fuel);
        if ((helm.fuel() == 0) && had) {
            tellPassengers(
                    airship,
                    MessageKey
                            .THE_AIRSHIP_S_FUEL_EP_HAS_RUN_OUT_THE_AIRSHIP_S_SPEED_WILL_BE_GREATLY_DECREASED_IN_THIS_CONDITION);
        } else if (helm.fuel() < LOW_FUEL) {
            tellPassengers(airship, MessageKey.THE_AIRSHIP_S_FUEL_EP_WILL_SOON_RUN_OUT);
        }
    }

    private static void tellPassengers(Vehicle airship, MessageKey line) {
        Replication.tell(airship.getPassengers(), MessageShown.of(line));
    }

    /** Its captain, its fuel or its speed. */
    public static void tellChanged(Vehicle airship) {
        WorldPartition.assertOwner();
        Replication.emit(airship, VehicleShown.of(airship));
    }
}
