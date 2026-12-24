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
package app.l2nx.highfive.scripts.quests.Q10505_JewelOfValakas;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.dragonjewel.DragonJewel;
import app.l2nx.highfive.scripts.quests.dragonjewel.DragonJewelCourse;
import lombok.RequiredArgsConstructor;

/**
 * Jewel of Valakas (10505)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q10505_JewelOfValakas implements Script {
    // NPC
    private static final int KLEIN = 31540;

    // Monster
    private static final int VALAKAS = 29028;

    // Items
    private static final int EMPTY_CRYSTAL = 21906;
    private static final int FILLED_CRYSTAL_VALAKAS_ENERGY = 21908;
    private static final int JEWEL_OF_VALAKAS = 21896;
    private static final int VACUALITE_FLOATING_STONE = 7267;

    // Misc
    private static final int MIN_LEVEL = 83;

    private final DragonJewelCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                DragonJewel.builder()
                        .questId(10505)
                        .npc(KLEIN)
                        .minLevel(MIN_LEVEL)
                        .dragon(VALAKAS)
                        .entryStone(VACUALITE_FLOATING_STONE)
                        .emptyCrystal(EMPTY_CRYSTAL)
                        .filledCrystal(FILLED_CRYSTAL_VALAKAS_ENERGY)
                        .jewel(JEWEL_OF_VALAKAS)
                        .build());
    }
}
