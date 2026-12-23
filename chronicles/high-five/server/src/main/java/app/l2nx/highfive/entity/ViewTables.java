/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;

/**
 * The tables of a view, which shrink only by {@code trim}. A removal would do it as well, at a fixed size: when a crowd leaves, the tables
 * of all who watch it have that size at once, and whoever leaves then pays for hundreds of them.
 */
final class ViewTables {
    private ViewTables() {}

    static class Seen extends ReferenceLinkedOpenHashSet<WorldObject> {
        private boolean trims;
        private boolean tooLarge;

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
