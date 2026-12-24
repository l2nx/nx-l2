/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.model;

/** Two teams by the parity of the load bot index, which a seeded character name ends in. */
public final class CharacterTeam {
    private static final int FIRST = 1;

    private CharacterTeam() {}

    public static int ofIndex(int index) {
        return FIRST + (index & 1);
    }
}
