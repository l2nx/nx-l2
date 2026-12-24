/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;

/** One bean per slice that keeps state for a player. No slice may depend on another's order inside a step. */
public interface PlayerLifecycle {
    /**
     * The rows are in memory, the stats are not calculated yet: attaches the components the character starts with. A
     * failure refuses the entry, since a save would take the rows of a missing component for deleted ones. Runs for a
     * new character as well, which has no rows; the player may be dropped afterwards without another call, so nothing is
     * started here.
     */
    default void loaded(Player player, SavedRows saved) {}

    default void entered(Player player) {}

    /** Follows each {@link #entered} once, still in the world and before the save. The components stay attached. */
    default void leaving(Player player) {}

    /** A game master in the world hides from the players or shows up again: {@code HiddenGameMasters} tells which. */
    default void hidingChanged(Player player) {}

    /**
     * Another class is active, by a switch to another class index or by a class transfer, and its skills are in. After a
     * switch the limits of HP, MP and CP follow and then the client is shown the new class. State per class is kept for all classes at once, so there is nothing to load here.
     */
    default void classChanged(Player player) {}

    /** The class at this index is gone or about to be replaced: forgets what was kept for it. */
    default void classRemoved(Player player, int classIndex) {}
}
