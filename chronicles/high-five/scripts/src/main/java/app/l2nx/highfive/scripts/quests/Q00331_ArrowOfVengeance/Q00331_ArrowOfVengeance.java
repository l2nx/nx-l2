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
package app.l2nx.highfive.scripts.quests.Q00331_ArrowOfVengeance;

import static app.l2nx.highfive.scripts.quests.piecework.Piecework.drop;
import static app.l2nx.highfive.scripts.quests.piecework.Piecework.price;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.piecework.Piecework;
import app.l2nx.highfive.scripts.quests.piecework.PieceworkCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Arrow for Vengeance (331)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00331_ArrowOfVengeance implements Script {
    // NPC
    private static final int BELTON = 30125;

    // Items
    private static final int HARPY_FEATHER = 1452;
    private static final int MEDUSA_VENOM = 1453;
    private static final int WYRMS_TOOTH = 1454;

    // Misc
    private static final int MIN_LEVEL = 32;
    private static final int HARPY_FEATHER_ADENA = 78;
    private static final int MEDUSA_VENOM_ADENA = 88;
    private static final int WYRMS_TOOTH_ADENA = 92;
    private static final int BONUS = 3100;
    private static final int BONUS_COUNT = 10;

    private static final Piecework WORK = Piecework.builder()
            .questId(331)
            .npc(BELTON)
            .minLevel(MIN_LEVEL)
            .prices(List.of(
                    price(HARPY_FEATHER, HARPY_FEATHER_ADENA),
                    price(MEDUSA_VENOM, MEDUSA_VENOM_ADENA),
                    price(WYRMS_TOOTH, WYRMS_TOOTH_ADENA)))
            .drops(Map.of(
                    20145, List.of(drop(HARPY_FEATHER, 0.59)), // Harpy
                    20158, List.of(drop(MEDUSA_VENOM, 0.61)), // Medusa
                    20176, List.of(drop(WYRMS_TOOTH, 0.6)))) // Wyrm
            .bonus(BONUS)
            .bonusFrom(BONUS_COUNT)
            .quitPage("-06.html")
            .continuePage("-07.html")
            .build();

    private final PieceworkCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, WORK);
    }
}
