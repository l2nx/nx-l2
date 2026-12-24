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
package app.l2nx.highfive.scripts.quests.Q00611_AllianceWithVarkaSilenos;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.alliance.Alliance;
import app.l2nx.highfive.scripts.quests.alliance.Alliance.Badge;
import app.l2nx.highfive.scripts.quests.alliance.AllianceCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Alliance with Varka Silenos (611)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00611_AllianceWithVarkaSilenos implements Script {
    // NPC
    private static final int NARAN_ASHANUK = 31378;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_SOLDIER_BADGE = Map.of(
            21324, 0.500, // Ketra Orc Footman
            21325, 0.500, // Ketra's War Hound
            21327, 0.509, // Ketra Orc Raider
            21328, 0.521, // Ketra Orc Scout
            21329, 0.519); // Ketra Orc Shaman
    private static final Map<Integer, Double> CHANCES_OF_AN_OFFICER_BADGE = Map.of(
            21331, 0.500, // Ketra Orc Warrior
            21332, 0.500, // Ketra Orc Lieutenant
            21334, 0.509, // Ketra Orc Medium
            21335, 0.518, // Ketra Orc Elite Soldier
            21336, 0.518, // Ketra Orc White Captain
            21338, 0.527, // Ketra Orc Seer
            21343, 0.628, // Ketra Commander
            21344, 0.604); // Ketra Elite Guard
    private static final Map<Integer, Double> CHANCES_OF_A_CAPTAIN_BADGE = Map.of(
            21339, 0.500, // Ketra Orc General
            21340, 0.500, // Ketra Orc Battalion Commander
            21342, 0.508, // Ketra Orc Grand Seer
            21345, 0.627, // Ketra's Head Shaman
            21346, 0.604, // Ketra's Head Guard
            21347, 0.649, // Ketra Prophet
            21348, 0.626, // Prophet's Guard
            21349, 0.626); // Prophet's Aide

    // Items
    private static final int KETRA_BADGE_SOLDIER = 7226;
    private static final int KETRA_BADGE_OFFICER = 7227;
    private static final int KETRA_BADGE_CAPTAIN = 7228;
    private static final int VALOR_FEATHER = 7229;
    private static final int WISDOM_FEATHER = 7230;
    private static final List<Integer> KETRA_MARKS = List.of(
            7211, // Mark of Ketra's Alliance - Level 1
            7212, // Mark of Ketra's Alliance - Level 2
            7213, // Mark of Ketra's Alliance - Level 3
            7214, // Mark of Ketra's Alliance - Level 4
            7215); // Mark of Ketra's Alliance - Level 5
    private static final List<Integer> VARKA_MARKS = List.of(
            7221, // Mark of Varka's Alliance - Level 1
            7222, // Mark of Varka's Alliance - Level 2
            7223, // Mark of Varka's Alliance - Level 3
            7224, // Mark of Varka's Alliance - Level 4
            7225); // Mark of Varka's Alliance - Level 5

    private static final Alliance ALLIANCE = Alliance.builder()
            .questId(611)
            .npc(NARAN_ASHANUK)
            .badges(List.of(
                    new Badge(KETRA_BADGE_SOLDIER, CHANCES_OF_A_SOLDIER_BADGE),
                    new Badge(KETRA_BADGE_OFFICER, CHANCES_OF_AN_OFFICER_BADGE),
                    new Badge(KETRA_BADGE_CAPTAIN, CHANCES_OF_A_CAPTAIN_BADGE)))
            .marks(VARKA_MARKS)
            .enemyMarks(KETRA_MARKS)
            .totemOfValor(VALOR_FEATHER)
            .totemOfWisdom(WISDOM_FEATHER)
            .build();

    private final AllianceCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, ALLIANCE);
    }
}
