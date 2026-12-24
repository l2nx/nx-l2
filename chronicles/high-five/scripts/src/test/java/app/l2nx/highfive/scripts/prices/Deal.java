/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.prices;

import java.util.Map;

/**
 * One way to turn things into others.
 *
 * @param where who offers it, in words
 * @param certain what comes every time
 * @param mean what comes on average, with everything that is certain
 */
record Deal(String where, Map<Thing, Double> price, Map<Thing, Double> certain, Map<Thing, Double> mean) {
    static final Thing ADENA = new Thing(57, 0);

    /** @param enchant 0 for a thing that is not enchanted, or cannot be */
    record Thing(int itemId, int enchant) {
        static Thing of(int itemId) {
            return new Thing(itemId, 0);
        }
    }

    static Deal certain(String where, Map<Thing, Double> price, Map<Thing, Double> goods) {
        return new Deal(where, price, goods, goods);
    }

    static Deal chance(String where, Map<Thing, Double> price, Map<Thing, Double> mean) {
        return new Deal(where, price, Map.of(), mean);
    }
}
