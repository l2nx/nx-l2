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
package app.l2nx.highfive.scripts.quests.alliance;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * What makes the alliance with one of the two tribes differ from the other: the course is the same,
 * {@link AllianceCourse}.
 *
 * @param npc who gives the quest; the pages are named after them
 * @param badges of the enemy tribe: soldier, officer, captain
 * @param marks of the alliance, from the first level to the fifth
 * @param enemyMarks with one of them the tribe sends the player away
 */
@Builder(toBuilder = true)
public record Alliance(
        int questId,
        int npc,
        List<Badge> badges,
        List<Integer> marks,
        List<Integer> enemyMarks,
        int totemOfValor,
        int totemOfWisdom) {

    /** @param chances of each monster that wears the badge to leave it, as a part of 1 */
    @Builder(toBuilder = true)
    public record Badge(int item, Map<Integer, Double> chances) {}

    String page(String ending) {
        return npc + ending;
    }
}
