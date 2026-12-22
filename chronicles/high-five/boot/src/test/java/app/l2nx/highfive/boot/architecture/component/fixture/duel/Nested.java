/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component.fixture.duel;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** Roots of a slice that hold their component as a closed nested type. */
public final class Nested {
    private Nested() {}

    public static final class Sound {
        private static final ComponentKey<Held> HELD = ComponentKey.of(Held.class);

        public static boolean holds(Player player) {
            return HELD.get(player) != null;
        }

        private record Held(int opponent) {}
    }

    public static final class KnowsPlayer {
        private static final ComponentKey<Held> HELD = ComponentKey.of(Held.class);

        public static boolean holds(Player player) {
            return HELD.get(player) != null;
        }

        private record Held(Player opponent) {}
    }
}
