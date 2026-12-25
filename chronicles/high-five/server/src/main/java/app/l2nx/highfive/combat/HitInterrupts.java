/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

/** What a hit may break off. */
public enum HitInterrupts {
    BOW,
    CAST,
    ALL;

    public boolean areFor(HitInterrupts action) {
        return (this == ALL) || (this == action);
    }
}
