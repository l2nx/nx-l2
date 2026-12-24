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
package app.l2nx.highfive.scripts.quests.Q00612_BattleAgainstKetraOrcs;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.tribewar.TribeWar;
import app.l2nx.highfive.scripts.quests.tribewar.TribeWarCourse;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Battle against Ketra Orcs (612)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00612_BattleAgainstKetraOrcs implements Script {
    // NPC
    private static final int ASHAS = 31377;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_TROPHY = Map.ofEntries(
            Map.entry(21324, 0.5), // Ketra Orc Footman
            Map.entry(21327, 0.51), // Ketra Orc Raider
            Map.entry(21328, 0.522), // Ketra Orc Scout
            Map.entry(21329, 0.519), // Ketra Orc Shaman
            Map.entry(21331, 0.529), // Ketra Orc Warrior
            Map.entry(21332, 0.529), // Ketra Orc Lieutenant
            Map.entry(21334, 0.539), // Ketra Orc Medium
            Map.entry(21336, 0.548), // Ketra Orc White Captain
            Map.entry(21338, 0.558), // Ketra Orc Seer
            Map.entry(21339, 0.568), // Ketra Orc General
            Map.entry(21340, 0.568), // Ketra Orc Battalion Commander
            Map.entry(21342, 0.578), // Ketra Orc Grand Seer
            Map.entry(21343, 0.664), // Ketra Commander
            Map.entry(21345, 0.713), // Ketra's Head Shaman
            Map.entry(21347, 0.738)); // Ketra Prophet

    // Items
    private static final int MOLAR = 7234;
    private static final int SEED = 7187;

    private static final TribeWar WAR = TribeWar.builder()
            .questId(612)
            .npc(ASHAS)
            .monsters(CHANCES_OF_A_TROPHY)
            .trophy(MOLAR)
            .currency(SEED)
            .build();

    private final TribeWarCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, WAR);
    }
}
