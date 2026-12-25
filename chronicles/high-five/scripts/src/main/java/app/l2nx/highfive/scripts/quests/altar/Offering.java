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
package app.l2nx.highfive.scripts.quests.altar;

import java.util.List;
import lombok.Builder;

/**
 * What makes one quest in which a boss is lured to an altar with an offering differ from the others: the course is the
 * same, {@link OfferingCourse}.
 *
 * @param giver who gives the quest and pays for it
 * @param voucher what the quest before gave, and the giver makes the offering of
 * @param countsFromStep the first step at which a member of the party gets the trophy
 * @param dyes six, one of them is the reward
 */
@Builder(toBuilder = true)
public record Offering(
        int questId,
        int giver,
        int altar,
        AltarBoss boss,
        int voucher,
        int offering,
        int trophy,
        int countsFromStep,
        List<Integer> dyes,
        Pages pages) {
    /**
     * Of the giver; those of the altar have the same endings in every quest.
     *
     * @param unfinished to a player who has used the offering and has no trophy
     * @param finished asks for the trophy
     * @param noTrophy in answer to a link of a player who has lost it
     */
    @Builder(toBuilder = true)
    public record Pages(
            String lowLevel,
            String noVoucher,
            String offer,
            String accepted,
            String reminder,
            String unfinished,
            String finished,
            String paid,
            String noTrophy) {}

    String altarPage(String ending) {
        return altar + ending;
    }
}
