/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.model;

import app.l2nx.highfive.entity.ComponentKey;

/** The player is in a duel, from the first blow allowed until the duel lets the player go. */
public record Duelist(int duel, Stage stage) {
    public static final ComponentKey<Duelist> KEY = ComponentKey.of(Duelist.class);

    public enum Stage {
        FIGHTING,
        DEFEATED,
        WINNER,
        /** Somebody or something from outside the duel took part in the fight. */
        INTERRUPTED
    }
}
