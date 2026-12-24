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
package app.l2nx.highfive.scripts.quests.mucrokian;

import java.util.Map;
import lombok.Builder;

/**
 * What one quest of the course has of its own: an NPC who trades recipes for the hides of Mucrokians, cheaper for who has
 * done an older quest.
 *
 * @param prerequisite the quest that makes the recipes cheaper
 * @param monsters chances of a hide in a thousand, by the monster
 * @param doubleHideMonster drops the hide that pays for two
 * @param doubleHidesOfAKill how many of those one kill gives
 * @param fullPricePage the reward list for who has not done the prerequisite
 * @param cheapPage the reward list for who has
 */
@Builder(toBuilder = true)
public record MucrokianHunt(
        int npc,
        Class<?> prerequisite,
        Map<Integer, Integer> monsters,
        int doubleHideMonster,
        int hide,
        int doubleHide,
        int doubleHidesOfAKill,
        String fullPricePage,
        String cheapPage,
        String paidPage,
        String shortPage) {}
