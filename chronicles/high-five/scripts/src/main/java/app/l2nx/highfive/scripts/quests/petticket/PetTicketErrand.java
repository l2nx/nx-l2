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
package app.l2nx.highfive.scripts.quests.petticket;

import java.util.List;
import lombok.Builder;

/**
 * What makes one errand for a pet ticket differ from the others: the course is the same, {@link PetTicketCourse}.
 *
 * @param npc who gives the quest and pays for it; their pages are named after them
 * @param helper who the assembled map is taken to
 * @param tool what the NPC asks for first
 * @param noToolPage for the link that hands over the tool when it is gone; {@code null} where the quest has no such page
 */
@Builder(toBuilder = true)
public record PetTicketErrand(
        int questId,
        int npc,
        int helper,
        int minLevel,
        List<Integer> monsters,
        int tool,
        String noToolPage,
        int mapPiece,
        int map,
        int ticket) {
    String page(String ending) {
        return npc + ending;
    }

    String helperPage(String ending) {
        return helper + ending;
    }
}
