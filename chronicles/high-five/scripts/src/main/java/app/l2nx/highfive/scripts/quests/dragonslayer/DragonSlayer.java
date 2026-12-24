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
package app.l2nx.highfive.scripts.quests.dragonslayer;

import lombok.Builder;

/**
 * What differs between the quests of the slayer of a dragon.
 *
 * @param entryStone without it the quest is not given
 * @param necklace the kill of the dragon turns it into the proof
 */
@Builder(toBuilder = true)
public record DragonSlayer(
        int questId,
        int npc,
        int dragon,
        int entryStone,
        int necklace,
        int proof,
        int circlet,
        long adena,
        long experience,
        int skillPoints) {}
