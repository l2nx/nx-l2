/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.model;

import app.l2nx.load.app.seed.place.HuntingPlaces;
import app.l2nx.load.bot.model.Position;
import java.util.Locale;

/**
 * Where the seeded characters of an account stand. A character stands in one place and a template serves every
 * scenario, so each place has its own character: an account holds one per plan, in the slots they were created in.
 */
public enum CharacterPlan {
    /** A circle inside the zone {@code colosseum_battle1}, which is 1,480 units across at its narrowest. */
    ARENA(0, "%s%d") {
        /** Neighbours are consecutive indexes, so each stands beside the other team, within melee reach. */
        @Override
        public Position position(int index, int bots) {
            final double radius = Math.min(RING_RADIUS, bots * SPACING / (2 * Math.PI));
            final double angle = 2 * Math.PI * index / bots;
            return RING_CENTER.toBuilder()
                    .x(RING_CENTER.x() + (int) Math.round(radius * Math.cos(angle)))
                    .y(RING_CENTER.y() + (int) Math.round(radius * Math.sin(angle)))
                    .build();
        }
    },

    /** The hunting places of the open world. */
    HUNTING(1, "%sh%d") {
        @Override
        public Position position(int index, int bots) {
            return HuntingPlaces.position(index);
        }
    };

    public static final Position RING_CENTER =
            Position.builder().x(149_498).y(46_045).z(-3_400).build();
    public static final int RING_RADIUS = 650;

    /** Under the reach of a melee attack, 40 units, so nobody has to run after a neighbour. */
    private static final int SPACING = 8;

    private final int slot;
    private final String nameFormat;

    CharacterPlan(int slot, String nameFormat) {
        this.slot = slot;
        this.nameFormat = nameFormat;
    }

    public abstract Position position(int index, int bots);

    public int slot() {
        return slot;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String characterName(String accountPrefix, int index) {
        return nameFormat.formatted(accountPrefix, index);
    }
}
