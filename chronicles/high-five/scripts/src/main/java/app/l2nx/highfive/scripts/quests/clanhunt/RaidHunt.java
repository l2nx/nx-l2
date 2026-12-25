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
package app.l2nx.highfive.scripts.quests.clanhunt;

import java.util.List;
import lombok.Builder;

/**
 * What makes one hunt for raid bosses differ from the other: the course is the same, {@link RaidHuntCourse}.
 *
 * @param npc who gives the quest; the pages are named after them
 * @param targets in the order of the pages, which count from 1
 * @param quitPage for a leader who gives up
 * @param deposedPage for who leads no clan any more
 */
@Builder(toBuilder = true)
public record RaidHunt(
        int questId, int npc, int minClanLevel, List<RaidTarget> targets, String quitPage, String deposedPage) {}
