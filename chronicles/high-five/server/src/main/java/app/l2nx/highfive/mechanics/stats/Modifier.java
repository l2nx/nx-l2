/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import lombok.Builder;

/** @param when {@code null} for a modifier that always counts */
@Builder(toBuilder = true)
public record Modifier(Stat stat, Op op, double value, When when) {
    /** In the order they apply; the formula of the stat runs between {@link #BASE} and {@link #MUL}. */
    public enum Op {
        SET,
        BASE,
        MUL,
        ADD
    }

    public static Modifier always(Stat stat, Op op, double value) {
        return new Modifier(stat, op, value, null);
    }

    public boolean changesNothing() {
        return ((op == Op.MUL) && (value == 1)) || (((op == Op.ADD) || (op == Op.BASE)) && (value == 0));
    }
}
