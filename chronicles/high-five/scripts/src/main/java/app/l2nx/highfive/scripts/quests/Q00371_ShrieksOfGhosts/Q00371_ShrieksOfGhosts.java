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
package app.l2nx.highfive.scripts.quests.Q00371_ShrieksOfGhosts;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.appraisal.Appraisal;
import app.l2nx.highfive.scripts.quests.appraisal.AppraisalCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Shrieks of Ghosts (371)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00371_ShrieksOfGhosts implements Script {
    // NPC
    private static final int REVA = 30867;

    // Items
    private static final int ANCIENT_ASH_URN = 5903;
    private static final int ANCIENT_PORCELAIN = 6002;
    private static final int ANCIENT_PORCELAIN_EXCELLENT = 6003;
    private static final int ANCIENT_PORCELAIN_HIGH_QUALITY = 6004;
    private static final int ANCIENT_PORCELAIN_LOW_QUALITY = 6005;
    private static final int ANCIENT_PORCELAIN_LOWEST_QUALITY = 6006;

    // Monsters
    private static final int HALLATES_WARRIOR = 20818;
    private static final int HALLATES_KNIGHT = 20820;
    private static final int HALLATES_COMMANDER = 20824;

    private static final Appraisal HUNT = Appraisal.builder()
            .questId(371)
            .giver(REVA)
            .minLevel(59)
            .trophy(ANCIENT_ASH_URN)
            .price(1000)
            .bonus(15000)
            .bigLotBonus(37700)
            .raw(ANCIENT_PORCELAIN)
            .monsters(Map.of(
                    HALLATES_WARRIOR, monster(350, 400),
                    HALLATES_KNIGHT, monster(583, 673),
                    HALLATES_COMMANDER, monster(458, 538)))
            .tooLowPage("30867-03.html")
            .offerPage("30867-01.htm")
            .storyPages(List.of())
            .acceptPage("30867-02.htm")
            .withRawPage("30867-04.html")
            .withoutRawPage("30867-10.html")
            .nothingToPayPage("30867-05.html")
            .paidPage("30867-06.html")
            .bigLotPaidPage("30867-07.html")
            .goOnPage("30867-08.html")
            .quitPage("30867-09.html")
            .nothingToAppraisePage("30929-03.html")
            .grades(List.of(
                    grade(ANCIENT_PORCELAIN_EXCELLENT, "30929-04.html"),
                    grade(ANCIENT_PORCELAIN_HIGH_QUALITY, "30929-05.html"),
                    grade(ANCIENT_PORCELAIN_LOW_QUALITY, "30929-06.html"),
                    grade(ANCIENT_PORCELAIN_LOWEST_QUALITY, "30929-07.html")))
            .brokenPage("30929-08.html")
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
