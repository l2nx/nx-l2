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
package app.l2nx.highfive.movement;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.Action;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.NextAction;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.movement.view.SeatTaken;
import app.l2nx.highfive.replication.Replication;

/** Who sits. How one sits down and gets up is for {@link Postures}. */
public final class Seats {
    private static final int SEAT = 1;
    private static final ComponentKey<Seated> SEATED = ComponentKey.of(Seated.class);

    private Seats() {}

    private record Seated() {}

    /** From the moment one begins to sit down until one is up again. */
    public static boolean isSitting(Player player) {
        return SEATED.get(player) != null;
    }

    public static void take(Player player) {
        SEATED.attach(player, new Seated());
    }

    public static void leave(Player player) {
        SEATED.detach(player);
    }

    /** A player on the way sits down once there. */
    public static void sitOrStand(Player player) {
        final WorldObject target = player.getTarget();
        if (isSitting(player) || !player.isMoving()) {
            sitOrStand(player, target);
        } else {
            player.getAI()
                    .setNextAction(new NextAction(Action.ARRIVED, Intention.MOVE_TO, () -> sitOrStand(player, target)));
        }
    }

    private static void sitOrStand(Player player, WorldObject target) {
        if (player.isMounted()) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (isSitting(player)) {
            Postures.standUp(player);
        } else if ((target instanceof StaticObject seat)
                && (seat.getType() == SEAT)
                && player.isInsideRadius2D(seat, StaticObject.INTERACTION_DISTANCE)) {
            takeSeat(player, seat);
        } else {
            Postures.sitDown(player);
        }
    }

    private static void takeSeat(Player player, StaticObject seat) {
        if (!Postures.canSitDown(player)) {
            // It says why not.
            Postures.sitDown(player);
            return;
        }
        final SeatTaken taken = new SeatTaken(player.getObjectId(), seat.getId());
        // The client of the player itself wants to know the seat before it sits down.
        player.tell(taken);
        Postures.sitDown(player);
        Replication.emit(player, taken);
    }
}
