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
package app.l2nx.highfive.scripts.quests.Q00355_FamilyHonor;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.appraisal.Appraisal;
import app.l2nx.highfive.scripts.quests.appraisal.AppraisalCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Family Honor (355)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00355_FamilyHonor implements Script {
    // NPC
    private static final int GALIBREDO = 30181;

    // Items
    private static final int GALFREDO_ROMERS_BUST = 4252;
    private static final int SCULPTOR_BERONA = 4350;
    private static final int ANCIENT_STATUE_PROTOTYPE = 4351;
    private static final int ANCIENT_STATUE_ORIGINAL = 4352;
    private static final int ANCIENT_STATUE_REPLICA = 4353;
    private static final int ANCIENT_STATUE_FORGERY = 4354;

    // Monsters
    private static final int TIMAK_ORC_TROOP_LEADER = 20767;
    private static final int TIMAK_ORC_TROOP_SHAMAN = 20768;
    private static final int TIMAK_ORC_TROOP_WARRIOR = 20769;
    private static final int TIMAK_ORC_TROOP_ARCHER = 20770;

    private static final Appraisal HUNT = Appraisal.builder()
            .questId(355)
            .giver(GALIBREDO)
            .minLevel(36)
            .trophy(GALFREDO_ROMERS_BUST)
            .price(120)
            .bonus(2800)
            .bigLotBonus(7800)
            .raw(SCULPTOR_BERONA)
            .monsters(Map.of(
                    TIMAK_ORC_TROOP_LEADER, monster(560, 684),
                    TIMAK_ORC_TROOP_SHAMAN, monster(530, 650),
                    TIMAK_ORC_TROOP_WARRIOR, monster(420, 516),
                    TIMAK_ORC_TROOP_ARCHER, monster(440, 560)))
            .tooLowPage("30181-04.html")
            .offerPage("30181-01.htm")
            .storyPages(List.of("30181-02.htm"))
            .acceptPage("30181-03.htm")
            .withRawPage("30181-11.html")
            .withoutRawPage("30181-05.html")
            .nothingToPayPage("30181-06.html")
            .paidPage("30181-08.html")
            .bigLotPaidPage("30181-07.html")
            .goOnPage("30181-09.html")
            .quitPage("30181-10.html")
            .nothingToAppraisePage("30929-08.html")
            .grades(List.of(
                    grade(ANCIENT_STATUE_PROTOTYPE, "30929-03.html"),
                    grade(ANCIENT_STATUE_ORIGINAL, "30929-04.html"),
                    grade(ANCIENT_STATUE_REPLICA, "30929-05.html"),
                    grade(ANCIENT_STATUE_FORGERY, "30929-06.html")))
            .brokenPage("30929-07.html")
            .build();

    private final AppraisalCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, HUNT);
    }

    private static Appraisal.Monster monster(int trophyBelow, int rawBelow) {
        return Appraisal.Monster.builder()
                .trophyBelow(trophyBelow)
                .rawBelow(rawBelow)
                .build();
    }

    private static Appraisal.Grade grade(int item, String page) {
        return Appraisal.Grade.builder().item(item).page(page).build();
    }
}
