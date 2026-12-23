/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** Who may name an object to the server, and which one. */
final class Clicks {
    /** The number of a click among the actions the penalty of a reported player may forbid. */
    private static final int CLICKING = -4;

    private Clicks() {}

    /** @return {@code null} when the player may not click it, which the player has been told */
    static WorldObject clickable(Player player, int handle) {
        if (player.inObserverMode()) {
            refuse(player, MessageKey.OBSERVERS_CANNOT_PARTICIPATE);
            return null;
        }
        if (Targets.isForbidden(player, CLICKING)) {
            refuse(player, MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            return null;
        }

        final WorldObject object = find(player, handle);
        if ((object == null) || !Targets.mayName(player, object)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return null;
        }
        return object;
    }

    private static void refuse(Player player, MessageKey reason) {
        player.getPort().emit(MessageShown.of(reason));
        player.getPort().emit(ActionCancelled.INSTANCE);
    }

    /** {@code null} for a handle that names nothing any more, as after several quick clicks on one item. */
    private static WorldObject find(Player player, int handle) {
        if (player.getTargetId() == handle) {
            return player.getTarget();
        }
        if (player.isInAirShip() && (player.getAirShip().getHelmObjectId() == handle)) {
            return player.getAirShip();
        }
        return World.findObject(handle);
    }
}
