/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

/** A packet or a view event that goes to the viewers of a creature. */
public interface CrowdEvent {
    Kind crowdKind();

    /** The rule table of {@code openspec/specs/game/client-view/crowd}: what happens to a player, and what far viewers get of it. */
    enum Kind {
        HIT(FarViewers.NEVER),
        CAST(FarViewers.NEVER),
        /** Of a skill without a cast: soulshots, potions, cubics, the taking of souls. */
        ANIMATION(FarViewers.NEVER),
        TURN(FarViewers.NEVER),
        TARGET(FarViewers.NEVER),
        /** Of a turn or a cast: who has seen it begin may be far by now, and would see it for ever. */
        END(FarViewers.AT_ONCE),
        /** Equipment, colours, title, visual effects, and the speeds. */
        APPEARANCE(FarViewers.LATER),
        /** A transformation or a mount, begun or ended. */
        SHAPE(FarViewers.AT_ONCE),
        MOVEMENT(FarViewers.AT_ONCE),
        /** Death, feigned death, resurrection, sitting down and getting up. */
        LIFE(FarViewers.AT_ONCE),
        COMBAT_STANCE(FarViewers.AT_ONCE),
        /** Emotes, level up, shop signs, picking up an item. */
        GESTURE(FarViewers.AT_ONCE),
        /** The rules do not name it. Far viewers are never kept from it, or a hole in the picture would go unnoticed. */
        OTHER(FarViewers.AT_ONCE);

        private final FarViewers farViewers;

        Kind(FarViewers farViewers) {
            this.farViewers = farViewers;
        }

        public FarViewers farViewers() {
            return farViewers;
        }
    }
}
