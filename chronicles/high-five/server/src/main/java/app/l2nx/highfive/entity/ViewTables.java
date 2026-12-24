/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;

/**
 * The tables of a view, which shrink only by {@code trim}. A removal would do it as well, at a fixed size: when a crowd leaves, the tables
 * of all who watch it have that size at once, and whoever leaves then pays for hundreds of them. They grow apart from each other for the
 * same reason: with one load factor the player who is the 769th in a place would make the tables of all others grow.
 */
final class ViewTables {
    private static final float LEAST_FILL = 0.5f;
    private static final float MOST_FILL = 0.75f;
    private static final int FILLS = 1 << 10;

    private ViewTables() {}

    /** @return the load factor for the tables of this viewer, always the same one */
    private static float fillOf(int viewerId) {
        return LEAST_FILL + (MOST_FILL - LEAST_FILL) * (HashCommon.mix(viewerId) & (FILLS - 1)) / FILLS;
    }

    static class Seen extends ReferenceLinkedOpenHashSet<WorldObject> {
        private boolean trims;
        private boolean tooLarge;

        Seen(int viewerId) {
            super(DEFAULT_INITIAL_SIZE, fillOf(viewerId));
        }

        /** A removal has found it mostly empty since the last trim. */
        boolean isTooLarge() {
            return tooLarge;
        }

        @Override
        protected void rehash(int newN) {
            if (trims || newN > n) {
                super.rehash(newN);
            } else {
                tooLarge = true;
            }
        }

        @Override
        public boolean trim() {
            tooLarge = false;
            trims = true;
            try {
                return super.trim();
            } finally {
                trims = false;
            }
        }
    }

    static class Told extends Int2IntOpenHashMap {
        private boolean trims;

        Told(int viewerId) {
            super(DEFAULT_INITIAL_SIZE, fillOf(viewerId));
        }

        @Override
        protected void rehash(int newN) {
            if (trims || newN > n) {
                super.rehash(newN);
            }
        }

        @Override
        public boolean trim() {
            trims = true;
            try {
                return super.trim();
            } finally {
                trims = false;
            }
        }
    }
}
