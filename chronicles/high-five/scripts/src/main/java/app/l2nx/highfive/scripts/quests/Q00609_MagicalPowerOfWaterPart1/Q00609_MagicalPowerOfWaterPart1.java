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
package app.l2nx.highfive.scripts.quests.Q00609_MagicalPowerOfWaterPart1;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.stolentotem.StolenTotem;
import app.l2nx.highfive.scripts.quests.stolentotem.StolenTotemCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Magical Power of Water - Part 1 (609)
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00609_MagicalPowerOfWaterPart1 implements Script {
    // NPCs
    private static final int WAHKAN = 31371;
    private static final int ASEFA = 31372;
    private static final int UDANS_BOX = 31561;

    // Monsters
    private static final List<Integer> VARKA = List.of(
            21350, // Varka Silenos Recruit
            21351, // Varka Silenos Footman
            21353, // Varka Silenos Scout
            21354, // Varka Silenos Hunter
            21355, // Varka Silenos Shaman
            21357, // Varka Silenos Priest
            21358, // Varka Silenos Warrior
            21360, // Varka Silenos Medium
            21361, // Varka Silenos Magus
            21362, // Varka Silenos Officer
            21364, // Varka Silenos Seer
            21365, // Varka Silenos Great Magus
            21366, // Varka Silenos General
            21368, // Varka Silenos Great Seer
            21369, // Varka's Commander
            21370, // Varka's Elite Guard
            21371, // Varka's Head Magus
            21372, // Varka's Head Guard
            21373, // Varka's Prophet
            21374, // Prophet's Guard
            21375); // Disciple of Prophet

    // Items
    private static final int STOLEN_GREEN_TOTEM = 7237;
    private static final int GREEN_TOTEM = 7238;
    private static final List<Integer> KETRA_MARKS = List.of(
            7211, // Mark of Ketra's Alliance - Level 1
            7212, // Mark of Ketra's Alliance - Level 2
            7213, // Mark of Ketra's Alliance - Level 3
            7214, // Mark of Ketra's Alliance - Level 4
            7215); // Mark of Ketra's Alliance - Level 5

    private static final StolenTotem THEFT = StolenTotem.builder()
            .questId(609)
            .messenger(WAHKAN)
            .guide(ASEFA)
            .box(UDANS_BOX)
            .marks(KETRA_MARKS)
            .enemies(VARKA)
            .prey(STOLEN_GREEN_TOTEM)
            .totem(GREEN_TOTEM)
            .warning(NpcStringId.YOU_CAN_T_AVOID_THE_EYES_OF_UDAN)
            .farewell(NpcStringId.UDAN_HAS_ALREADY_SEEN_YOUR_FACE)
            .build();

    private final StolenTotemCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, THEFT);
    }
}
