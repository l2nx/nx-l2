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
package app.l2nx.highfive.scripts.quests.Q00606_BattleAgainstVarkaSilenos;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.tribewar.TribeWar;
import app.l2nx.highfive.scripts.quests.tribewar.TribeWarCourse;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Battle against Varka Silenos (606)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00606_BattleAgainstVarkaSilenos implements Script {
    // NPC
    private static final int KADUN = 31370;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_TROPHY = Map.ofEntries(
            Map.entry(21350, 0.5), // Varka Silenos Recruit
            Map.entry(21353, 0.51), // Varka Silenos Scout
            Map.entry(21354, 0.522), // Varka Silenos Hunter
            Map.entry(21355, 0.519), // Varka Silenos Shaman
            Map.entry(21357, 0.529), // Varka Silenos Priest
            Map.entry(21358, 0.529), // Varka Silenos Warrior
            Map.entry(21360, 0.539), // Varka Silenos Medium
            Map.entry(21362, 0.539), // Varka Silenos Officer
            Map.entry(21364, 0.558), // Varka Silenos Seer
            Map.entry(21365, 0.568), // Varka Silenos Great Magus
            Map.entry(21366, 0.568), // Varka Silenos General
            Map.entry(21368, 0.568), // Varka Silenos Great Seer
            Map.entry(21369, 0.664), // Varka's Commander
            Map.entry(21371, 0.713), // Varka's Head Magus
            Map.entry(21373, 0.738)); // Varka's Prophet

    // Items
    private static final int MANE = 7233;
    private static final int HORN = 7186;

    private static final TribeWar WAR = TribeWar.builder()
            .questId(606)
            .npc(KADUN)
            .monsters(CHANCES_OF_A_TROPHY)
            .trophy(MANE)
            .currency(HORN)
            .build();

    private final TribeWarCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, WAR);
    }
}
