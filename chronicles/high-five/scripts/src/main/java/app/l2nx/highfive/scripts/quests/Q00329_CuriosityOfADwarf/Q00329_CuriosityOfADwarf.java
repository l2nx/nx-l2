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
package app.l2nx.highfive.scripts.quests.Q00329_CuriosityOfADwarf;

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
 * Curiosity Of A Dwarf (329)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00329_CuriosityOfADwarf implements Script {
    // NPC
    private static final int TRADER_ROLENTO = 30437;

    // Items
    private static final int GOLEM_HEARTSTONE = 1346;
    private static final int BROKEN_HEARTSTONE = 1365;

    // Misc
    private static final int GOLEM_HEARTSTONE_ADENA = 1000;
    private static final int BROKEN_HEARTSTONE_ADENA = 50;
    private static final int BONUS = 1183;
    private static final int BONUS_COUNT = 10;
    private static final int MIN_LEVEL = 33;

    private static final Piecework WORK = Piecework.builder()
            .questId(329)
            .npc(TRADER_ROLENTO)
            .minLevel(MIN_LEVEL)
            .prices(List.of(
                    price(GOLEM_HEARTSTONE, GOLEM_HEARTSTONE_ADENA), price(BROKEN_HEARTSTONE, BROKEN_HEARTSTONE_ADENA)))
            .drops(Map.of(
                    20083, List.of(drop(GOLEM_HEARTSTONE, 0.03), drop(BROKEN_HEARTSTONE, 0.51)), // Granitic Golem
                    20085, List.of(drop(GOLEM_HEARTSTONE, 0.03), drop(BROKEN_HEARTSTONE, 0.55)))) // Puncher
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
