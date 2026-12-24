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
package app.l2nx.highfive.scripts.quests.Q10291_FireDragonDestroyer;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.dragonslayer.DragonSlayer;
import app.l2nx.highfive.scripts.quests.dragonslayer.DragonSlayerCourse;
import lombok.RequiredArgsConstructor;

/**
 * Fire Dragon Destroyer (10291)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q10291_FireDragonDestroyer implements Script {
    // NPC
    private static final int KLEIN = 31540;

    // Monster
    private static final int VALAKAS = 29028;

    // Items
    private static final int FLOATING_STONE = 7267;
    private static final int POOR_NECKLACE = 15524;
    private static final int VALOR_NECKLACE = 15525;

    // Reward
    private static final int VALAKAS_SLAYER_CIRCLET = 8567;
    private static final int ADENA = 126_549;
    private static final int EXPERIENCE = 717_291;
    private static final int SKILL_POINTS = 77_397;

    private final DragonSlayerCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                DragonSlayer.builder()
                        .questId(10291)
                        .npc(KLEIN)
                        .dragon(VALAKAS)
                        .entryStone(FLOATING_STONE)
                        .necklace(POOR_NECKLACE)
                        .proof(VALOR_NECKLACE)
                        .circlet(VALAKAS_SLAYER_CIRCLET)
                        .adena(ADENA)
                        .experience(EXPERIENCE)
                        .skillPoints(SKILL_POINTS)
                        .build());
    }
}
