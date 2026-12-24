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
package app.l2nx.highfive.scripts.quests.homeward;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import java.util.function.Function;
import java.util.function.Supplier;
import lombok.Builder;

/**
 * What makes one errand for a lost traveller differ from the others: the course is the same, {@link HomewardCourse}.
 *
 * @param traveller who gives the quest, takes what they need for the way and leaves; their pages are named after them
 * @param family who pays for the help
 * @param need what the traveller takes
 * @param startedPage the traveller's page for who has the quest already
 * @param acceptedPage what the traveller says to who helps them
 * @param reward pays the player and returns the page of the family
 */
@Builder(toBuilder = true)
public record HomewardErrand(
        int questId,
        int traveller,
        int family,
        int minLevel,
        ItemHolder need,
        String startedPage,
        Supplier<String> acceptedPage,
        Function<Player, String> reward) {
    String page(String ending) {
        return traveller + ending;
    }
}
