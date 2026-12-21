/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;
import java.util.List;

/** One bean per slice that keeps state for a player. No slice may depend on another's order inside a step. */
public interface PlayerLifecycle {
    /**
     * The rows are in memory, the stats are not calculated yet: attaches the components the character starts with. A
     * failure refuses the entry, since a save would take the rows of a missing component for deleted ones. Runs for a
     * new character as well, which has no rows; the player may be dropped afterwards without another call, so nothing is
     * started here.
     */
    default void loaded(Player player) {}

    default void entered(Player player) {}

    /** Follows each {@link #entered} once, still in the world and before the save. The components stay attached. */
    default void leaving(Player player) {}

    /**
     * Builds the components for the class about to become active and changes nothing yet. A failure keeps the class the
     * character has.
     */
    default List<ComponentKey.Attachment<?>> switching(Player player, int classIndex) {
        return List.of();
    }

    /** The class is active and the stats are calculated. */
    default void classChanged(Player player) {}
}
