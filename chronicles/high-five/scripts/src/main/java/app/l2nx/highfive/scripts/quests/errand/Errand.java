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
package app.l2nx.highfive.scripts.quests.errand;

import lombok.Builder;

/**
 * What makes one errand differ from another: the course is the same, {@link ErrandCourse}.
 *
 * @param sender who gives the quest; their pages are named after them
 * @param receiver who is visited and pays; their pages are named after them
 * @param adena 0 when the errand pays experience only
 */
@Builder(toBuilder = true)
public record Errand(int questId, int sender, int receiver, int minLevel, long adena, long exp, int sp) {}
