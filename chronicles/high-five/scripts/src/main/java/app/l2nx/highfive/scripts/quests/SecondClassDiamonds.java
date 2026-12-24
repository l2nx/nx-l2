/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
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
