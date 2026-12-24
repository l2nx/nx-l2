/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;

/** The fight for a hall in one siege. A new one is made when the siege begins, and it goes with its end. */
public interface HallBattle {
    /** The siege is under way. */
    default void begins() {}

    /** Whoever has won has the hall by now. */
    default void ends() {}

    /** A clan has left in the middle, for example because it was dissolved. It is no attacker any more. */
    default void left(int clanId) {}

    /** @return where one who has died comes back to, {@code null} for no place of the battle */
    default Location placeOf(Player player) {
        return null;
    }
}
