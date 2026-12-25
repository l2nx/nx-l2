/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.quests.Q00615_MagicalPowerOfFirePart1;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.stolentotem.StolenTotem;
import app.l2nx.highfive.scripts.quests.stolentotem.StolenTotemCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Magical Power of Fire - Part 1 (615)
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00615_MagicalPowerOfFirePart1 implements Script {
    // NPCs
    private static final int NARAN = 31378;
    private static final int UDAN = 31379;
    private static final int ASEFAS_BOX = 31559;

    // Monsters
    private static final List<Integer> KETRA = List.of(
            21324, // Ketra Orc Footman
            21325, // Ketra's War Hound
            21327, // Ketra Orc Raider
            21328, // Ketra Orc Scout
            21329, // Ketra Orc Shaman
            21331, // Ketra Orc Warrior
            21332, // Ketra Orc Lieutenant
            21334, // Ketra Orc Medium
            21335, // Ketra Orc Elite Soldier
            21336, // Ketra Orc White Captain
            21338, // Ketra Orc Seer
            21339, // Ketra Orc General
            21340, // Ketra Orc Battalion Commander
            21342, // Ketra Orc Grand Seer
            21343, // Ketra Commander
            21344, // Ketra Elite Guard
            21345, // Ketra's Head Shaman
            21346, // Ketra's Head Guard
            21347, // Ketra Prophet
            21348, // Prophet's Guard
            21349); // Prophet's Aide

    // Items
    private static final int STOLEN_RED_TOTEM = 7242;
    private static final int RED_TOTEM = 7243;
    private static final List<Integer> VARKA_MARKS = List.of(
            7221, // Mark of Varka's Alliance - Level 1
            7222, // Mark of Varka's Alliance - Level 2
            7223, // Mark of Varka's Alliance - Level 3
            7224, // Mark of Varka's Alliance - Level 4
            7225); // Mark of Varka's Alliance - Level 5

    private static final StolenTotem THEFT = StolenTotem.builder()
            .questId(615)
            .messenger(NARAN)
            .guide(UDAN)
            .box(ASEFAS_BOX)
            .marks(VARKA_MARKS)
            .enemies(KETRA)
            .prey(STOLEN_RED_TOTEM)
            .totem(RED_TOTEM)
            .warning(NpcStringId.YOU_CAN_T_AVOID_THE_EYES_OF_ASEFA)
            .farewell(NpcStringId.ASEFA_HAS_ALREADY_SEEN_YOUR_FACE)
            .build();

    private final StolenTotemCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, THEFT);
    }
}
