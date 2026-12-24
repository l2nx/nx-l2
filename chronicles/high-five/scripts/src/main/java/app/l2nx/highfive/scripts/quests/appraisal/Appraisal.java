/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.appraisal;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * What makes one hunt with an appraisal differ from another: the course is the same, {@link AppraisalCourse}.
 *
 * @param trophy the quest item the giver pays for, by the piece
 * @param raw what the antique dealer appraises; no quest item
 * @param storyPages read between the offer and the answer
 * @param nothingToPayPage also the name of the link that asks for the pay
 * @param grades what an appraisal can bring, from the rarest on
 */
@Builder(toBuilder = true)
public record Appraisal(
        int questId,
        int giver,
        int minLevel,
        int trophy,
        int price,
        int bonus,
        int bigLotBonus,
        int raw,
        Map<Integer, Appraisal.Monster> monsters,
        String tooLowPage,
        String offerPage,
        List<String> storyPages,
        String acceptPage,
        String withRawPage,
        String withoutRawPage,
        String nothingToPayPage,
        String paidPage,
        String bigLotPaidPage,
        String goOnPage,
        String quitPage,
        String nothingToAppraisePage,
        List<Appraisal.Grade> grades,
        String brokenPage) {

    /** Both out of 1000, for one roll: below the first a trophy, else below the second something to appraise. */
    @Builder(toBuilder = true)
    public record Monster(int trophyBelow, int rawBelow) {}

    @Builder(toBuilder = true)
    public record Grade(int item, String page) {}
}
