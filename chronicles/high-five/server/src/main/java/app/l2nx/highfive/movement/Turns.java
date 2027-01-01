/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.util.PacketLimit;

/** Turning on the spot with the keys. */
public final class Turns {
    /** A heading is a part of 65536. */
    public static final int CIRCLE = 0xFFFF;

    private Turns() {}

    public static boolean mayTurn(Player player) {
        return GameSettings.KEYBOARD.get().enabled()
                && player.getClient().getFloodProtectors().admits(PacketLimit.ROTATION);
    }

    /**
     * A held player keeps its heading. A rooted one is not held: it attacks and casts, and that turns it. An observer is
     * paralysed by the server, and only its view turns.
     */
    public static boolean isHeld(Player player) {
        return (player.isAlikeDead()
                        || player.isStunned()
                        || player.isSleeping()
                        || player.isParalyzed()
                        || player.isOutOfControl())
                && !Observers.isObserver(player);
    }

    /** The captain of an airship turns the ship. */
    public static WorldObject steeredBy(Player player) {
        return Helm.isHeldBy(player) ? Vehicle.of(player) : player;
    }
}
