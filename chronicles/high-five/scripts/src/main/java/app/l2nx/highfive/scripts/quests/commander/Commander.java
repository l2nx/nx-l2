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
package app.l2nx.highfive.scripts.quests.commander;

import lombok.Builder;

/**
 * What makes one quest against a commander of the enemy tribe differ from the others: the course is the same,
 * {@link CommanderCourse}.
 *
 * @param npc who gives the quest; the pages are named after them
 * @param head the proof that the monster is slain
 * @param alliance the mark of the alliance the quest asks for
 */
@Builder(toBuilder = true)
public record Commander(int questId, int npc, int monster, int head, int reward, int alliance) {
    String page(String ending) {
        return npc + ending;
    }
}
