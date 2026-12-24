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
package app.l2nx.highfive.scripts.quests.Q00326_VanquishRemnants;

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
 * Vanquish Remnants (326)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00326_VanquishRemnants implements Script {
    // NPC
    private static final int LEOPOLD = 30435;

    // Items
    private static final int RED_CROSS_BADGE = 1359;
    private static final int BLUE_CROSS_BADGE = 1360;
    private static final int BLACK_CROSS_BADGE = 1361;
    private static final int BLACK_LION_MARK = 1369;

    // Misc
    private static final int MIN_LEVEL = 21;
    private static final int BONUS = 4320;
    private static final int BONUS_COUNT = 10;
    private static final int MARK_COUNT = 100;

    private static final Piecework WORK = Piecework.builder()
            .questId(326)
            .npc(LEOPOLD)
            .minLevel(MIN_LEVEL)
            .prices(List.of(price(RED_CROSS_BADGE, 46), price(BLUE_CROSS_BADGE, 52), price(BLACK_CROSS_BADGE, 58)))
            .drops(Map.of(
                    20053, List.of(drop(RED_CROSS_BADGE, 0.61)), // Ol Mahum Patrol
                    20058, List.of(drop(RED_CROSS_BADGE, 0.61)), // Ol Mahum Guard
                    20061, List.of(drop(BLUE_CROSS_BADGE, 0.57)), // Ol Mahum Remnants
                    20063, List.of(drop(BLUE_CROSS_BADGE, 0.63)), // Ol Mahum Shooter
                    20066, List.of(drop(BLACK_CROSS_BADGE, 0.59)), // Ol Mahum Captain
                    20436, List.of(drop(BLUE_CROSS_BADGE, 0.55)), // Ol Mahum Supplier
                    20437, List.of(drop(RED_CROSS_BADGE, 0.59)), // Ol Mahum Recruit
                    20438, List.of(drop(BLACK_CROSS_BADGE, 0.6)), // Ol Mahum General
                    20439, List.of(drop(BLUE_CROSS_BADGE, 0.62)))) // Ol Mahum Officer
            .bonus(BONUS)
            .bonusFrom(BONUS_COUNT)
            .quitPage("-07.html")
            .continuePage("-08.html")
            .mark(Piecework.Mark.builder()
                    .item(BLACK_LION_MARK)
                    .pieces(MARK_COUNT)
                    .givenPage("-06.html")
                    .ownedPage("-09.html")
                    .build())
            .build();

    private final PieceworkCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, WORK);
    }
}
