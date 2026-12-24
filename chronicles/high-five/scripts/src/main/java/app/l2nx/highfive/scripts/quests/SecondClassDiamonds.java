/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.CharacterValue;

/** Every quest for a second class gives dimensional diamonds, and a character gets them from one of them only. */
public final class SecondClassDiamonds {
    private static final CharacterValue GIVEN = CharacterValue.named("SecondClassDiamonds", "given");

    private SecondClassDiamonds() {}

    public static boolean areDueTo(Player player) {
        return GIVEN.of(player) == 0;
    }

    public static void given(Player player) {
        GIVEN.set(player, 1);
    }
}
