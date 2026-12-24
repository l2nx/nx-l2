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
package app.l2nx.highfive.scripts.quests.travelerpass;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import lombok.Builder;

/**
 * What makes one first trip to Giran differ from the others: the course is the same, {@link TravelerPassCourse}.
 *
 * @param guide who gives the quest and pays at its end
 * @param sponsor who hands the player the thing to deliver
 * @param addressee who it is delivered to
 */
@Builder(toBuilder = true)
public record TravelerPass(
        int questId,
        Race race,
        int guide,
        int sponsor,
        int addressee,
        int delivered,
        String offerPage,
        String refusalPage) {}
