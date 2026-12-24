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
package app.l2nx.highfive.scripts.quests.reedfield;

import java.util.List;
import lombok.Builder;

/**
 * What makes one of the two errands of the Reed Field differ from the other: the course is the same,
 * {@link ReedFieldCourse}.
 *
 * @param npc who gives the quest; the pages up to the yes are named after them
 * @param certificate the paper of the Winds of Change that lets the player in, handed over at the end
 * @param rival the other errand: who completed it cannot do this one
 * @param machine always leaves a piece
 * @param spirits may leave a fragment
 */
@Builder(toBuilder = true)
public record ReedFieldErrand(
        int questId,
        int npc,
        int certificate,
        Class<?> rival,
        int machine,
        int piece,
        List<Integer> spirits,
        int fragment,
        String noPieceYetPage,
        String somePiecesPage,
        String piecesBroughtPage,
        String sentForFragmentsPage,
        String noFragmentYetPage,
        String someFragmentsPage,
        String rewardPage,
        String completedPage,
        String rivalCompletedPage) {
    String page(String ending) {
        return npc + ending;
    }
}
