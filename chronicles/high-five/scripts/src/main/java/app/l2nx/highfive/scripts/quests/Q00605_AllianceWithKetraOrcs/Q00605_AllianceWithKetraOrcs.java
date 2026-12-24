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
package app.l2nx.highfive.scripts.quests.Q00605_AllianceWithKetraOrcs;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.alliance.Alliance;
import app.l2nx.highfive.scripts.quests.alliance.Alliance.Badge;
import app.l2nx.highfive.scripts.quests.alliance.AllianceCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Alliance with Ketra Orcs (605)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00605_AllianceWithKetraOrcs implements Script {
    // NPC
    private static final int WAHKAN = 31371;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_SOLDIER_BADGE = Map.of(
            21350, 0.500, // Varka Silenos Recruit
            21351, 0.500, // Varka Silenos Footman
            21353, 0.509, // Varka Silenos Scout
            21354, 0.521, // Varka Silenos Hunter
            21355, 0.519); // Varka Silenos Shaman
    private static final Map<Integer, Double> CHANCES_OF_AN_OFFICER_BADGE = Map.of(
            21357, 0.500, // Varka Silenos Priest
            21358, 0.500, // Varka Silenos Warrior
            21360, 0.509, // Varka Silenos Medium
            21361, 0.518, // Varka Silenos Magus
            21362, 0.518, // Varka Silenos Officer
            21364, 0.527, // Varka Silenos Seer
            21369, 0.628, // Varka's Commander
            21370, 0.604); // Varka's Elite Guard
    private static final Map<Integer, Double> CHANCES_OF_A_CAPTAIN_BADGE = Map.of(
            21365, 0.500, // Varka Silenos Great Magus
            21366, 0.500, // Varka Silenos General
            21368, 0.508, // Varka Silenos Great Seer
            21371, 0.627, // Varka's Head Magus
            21372, 0.604, // Varka's Head Guard
            21373, 0.649, // Varka's Prophet
            21374, 0.626, // Prophet's Guard
            21375, 0.626); // Disciple of Prophet

    // Items
    private static final int VARKA_BADGE_SOLDIER = 7216;
    private static final int VARKA_BADGE_OFFICER = 7217;
    private static final int VARKA_BADGE_CAPTAIN = 7218;
    private static final int VALOR_TOTEM = 7219;
    private static final int WISDOM_TOTEM = 7220;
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
            .questId(605)
            .npc(WAHKAN)
            .badges(List.of(
                    new Badge(VARKA_BADGE_SOLDIER, CHANCES_OF_A_SOLDIER_BADGE),
                    new Badge(VARKA_BADGE_OFFICER, CHANCES_OF_AN_OFFICER_BADGE),
                    new Badge(VARKA_BADGE_CAPTAIN, CHANCES_OF_A_CAPTAIN_BADGE)))
            .marks(KETRA_MARKS)
            .enemyMarks(VARKA_MARKS)
            .totemOfValor(VALOR_TOTEM)
            .totemOfWisdom(WISDOM_TOTEM)
            .build();

    private final AllianceCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, ALLIANCE);
    }
}
