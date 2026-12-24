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
package app.l2nx.highfive.scripts.quests.tribewar;

import java.util.Map;
import lombok.Builder;

/**
 * What makes one quest of the war of the two tribes differ from the other: the course is the same,
 * {@link TribeWarCourse}.
 *
 * @param npc who gives the quest; the pages are named after them
 * @param monsters the chance of each to leave a trophy, as a part of 1
 * @param currency what the trophies are traded for
 */
@Builder(toBuilder = true)
public record TribeWar(int questId, int npc, Map<Integer, Double> monsters, int trophy, int currency) {
    String page(String ending) {
        return npc + ending;
    }
}
