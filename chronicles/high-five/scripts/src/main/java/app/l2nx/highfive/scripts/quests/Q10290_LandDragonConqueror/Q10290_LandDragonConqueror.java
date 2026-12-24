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
package app.l2nx.highfive.scripts.quests.Q10290_LandDragonConqueror;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.dragonslayer.DragonSlayer;
import app.l2nx.highfive.scripts.quests.dragonslayer.DragonSlayerCourse;
import lombok.RequiredArgsConstructor;

/**
 * Land Dragon Conqueror (10290)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q10290_LandDragonConqueror implements Script {
    // NPC
    private static final int THEODRIC = 30755;

    // Monster
    private static final int ANTHARAS = 29068;

    // Items
    private static final int PORTAL_STONE = 3865;
    private static final int SHABBY_NECKLACE = 15522;
    private static final int MIRACLE_NECKLACE = 15523;

    // Reward
    private static final int ANTHARAS_SLAYER_CIRCLET = 8568;
    private static final int ADENA = 131_236;
    private static final int EXPERIENCE = 702_557;
    private static final int SKILL_POINTS = 76_334;

    private final DragonSlayerCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                DragonSlayer.builder()
                        .questId(10290)
                        .npc(THEODRIC)
                        .dragon(ANTHARAS)
                        .entryStone(PORTAL_STONE)
                        .necklace(SHABBY_NECKLACE)
                        .proof(MIRACLE_NECKLACE)
                        .circlet(ANTHARAS_SLAYER_CIRCLET)
                        .adena(ADENA)
                        .experience(EXPERIENCE)
                        .skillPoints(SKILL_POINTS)
                        .build());
    }
}
