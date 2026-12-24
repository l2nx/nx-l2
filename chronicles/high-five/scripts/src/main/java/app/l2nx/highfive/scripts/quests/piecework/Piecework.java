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
package app.l2nx.highfive.scripts.quests.piecework;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * What one quest of the course has of its own: an NPC who pays by the piece for what monsters drop, with a bonus for many
 * pieces brought at once.
 *
 * @param prices in the order the pieces leave the player
 * @param drops of each monster, the pieces of which one kill gives at most one
 * @param quitPage the number of the page that ends the quest
 * @param mark {@code null} when the NPC gives none
 */
@Builder(toBuilder = true)
public record Piecework(
        int questId,
        int npc,
        int minLevel,
        List<Price> prices,
        Map<Integer, List<Drop>> drops,
        int bonus,
        int bonusFrom,
        String quitPage,
        String continuePage,
        Mark mark) {

    @Builder(toBuilder = true)
    public record Price(int item, int adena) {}

    /** @param chance of this piece from one kill, as a part of 1 */
    @Builder(toBuilder = true)
    public record Drop(int item, double chance) {}

    /** Given once, to who brings this many pieces at once. */
    @Builder(toBuilder = true)
    public record Mark(int item, int pieces, String givenPage, String ownedPage) {}

    public static Price price(int item, int adena) {
        return new Price(item, adena);
    }

    public static Drop drop(int item, double chance) {
        return new Drop(item, chance);
    }

    String page(String ending) {
        return npc + ending;
    }
}
