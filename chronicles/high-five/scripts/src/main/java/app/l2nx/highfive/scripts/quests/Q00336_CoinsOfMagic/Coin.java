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
package app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic;

import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** What the members of the guild collect. Anybody may sell and trade them: none is a quest item. */
@Getter
@RequiredArgsConstructor
enum Coin {
    BLOOD_MEDUSA(3472),
    BLOOD_WEREWOLF(3473),
    BLOOD_BASILISK(3474),
    BLOOD_DREVANUL(3475),
    BLOOD_SUCCUBUS(3476),
    BLOOD_DRAGON(3477),
    BELETHS_BLOOD_DRAGON(3478),
    MANAKS_BLOOD_WEREWOLF(3479),
    NIAS_BLOOD_MEDUSA(3480),
    GOLD_DRAGON(3481),
    GOLD_WYVERN(3482),
    GOLD_KNIGHT(3483),
    GOLD_GIANT(3484),
    GOLD_DRAKE(3485),
    GOLD_WYRM(3486),
    BELETHS_GOLD_DRAGON(3487),
    MANAKS_GOLD_GIANT(3488),
    NIAS_GOLD_WYVERN(3489),
    SILVER_UNICORN(3490),
    SILVER_FAIRY(3491),
    SILVER_DRYAD(3492),
    SILVER_DRAGON(3493),
    SILVER_GOLEM(3494),
    SILVER_UNDINE(3495),
    BELETHS_SILVER_DRAGON(3496),
    MANAKS_SILVER_DRYAD(3497),
    NIAS_SILVER_FAIRY(3498);

    private final int itemId;

    ItemHolder times(int count) {
        return Items.item(itemId, count);
    }
}
