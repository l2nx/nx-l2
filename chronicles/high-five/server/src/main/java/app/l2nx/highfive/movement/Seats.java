/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.Action;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.NextAction;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.movement.view.SeatTaken;
import app.l2nx.highfive.replication.Replication;

public final class Seats {
    private static final int SEAT = 1;

    private Seats() {}

    /** A player on the way sits down once there. */
    public static void sitOrStand(Player player) {
        final WorldObject target = player.getTarget();
        if (player.isSitting() || !player.isMoving() || player.isFakeDeath()) {
            sitOrStand(player, target);
        } else {
            player.getAI()
                    .setNextAction(new NextAction(Action.ARRIVED, Intention.MOVE_TO, () -> sitOrStand(player, target)));
        }
    }

    private static void sitOrStand(Player player, WorldObject target) {
        if (player.getMountType() != MountType.NONE) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (player.isFakeDeath()) {
            player.stopEffects(EffectType.FAKE_DEATH);
        } else if (player.isSitting()) {
            player.standUp();
        } else if ((target instanceof StaticObject seat)
                && (seat.getType() == SEAT)
                && player.isInsideRadius2D(seat, StaticObject.INTERACTION_DISTANCE)) {
            final SeatTaken taken = new SeatTaken(player.getObjectId(), seat.getId());
            // The client of the player itself wants to know the seat before it sits down.
            player.tell(taken);
            player.sitDown();
            Replication.emit(player, taken);
        } else {
            player.sitDown();
        }
    }
}
