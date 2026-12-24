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
package app.l2nx.highfive.scripts.quests.Q00328_SenseForBusiness;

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
 * Sense for Business (328)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00328_SenseForBusiness implements Script {
    // NPC
    private static final int SARIEN = 30436;

    // Items
    private static final int MONSTER_EYE_CARCASS = 1347;
    private static final int MONSTER_EYE_LENS = 1366;
    private static final int BASILISK_GIZZARD = 1348;

    // Misc
    private static final int MONSTER_EYE_CARCASS_ADENA = 25;
    private static final int MONSTER_EYE_LENS_ADENA = 1000;
    private static final int BASILISK_GIZZARD_ADENA = 60;
    private static final int BONUS = 618;
    private static final int BONUS_COUNT = 10;
    private static final int MIN_LEVEL = 21;

    private static final Piecework WORK = Piecework.builder()
            .questId(328)
            .npc(SARIEN)
            .minLevel(MIN_LEVEL)
            .prices(List.of(
                    price(MONSTER_EYE_CARCASS, MONSTER_EYE_CARCASS_ADENA),
                    price(MONSTER_EYE_LENS, MONSTER_EYE_LENS_ADENA),
                    price(BASILISK_GIZZARD, BASILISK_GIZZARD_ADENA)))
            .drops(Map.of(
                    20055, List.of(drop(MONSTER_EYE_CARCASS, 0.61), drop(MONSTER_EYE_LENS, 0.01)),
                    20059, List.of(drop(MONSTER_EYE_CARCASS, 0.61), drop(MONSTER_EYE_LENS, 0.01)),
                    20067, List.of(drop(MONSTER_EYE_CARCASS, 0.72), drop(MONSTER_EYE_LENS, 0.02)),
                    20068, List.of(drop(MONSTER_EYE_CARCASS, 0.78), drop(MONSTER_EYE_LENS, 0.01)),
                    20070, List.of(drop(BASILISK_GIZZARD, 0.6)),
                    20072, List.of(drop(BASILISK_GIZZARD, 0.63))))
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
