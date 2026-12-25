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
import java.util.List;
import lombok.Builder;

/**
 * What Sorint gives for coins.
 *
 * @param page with the thanks for the coins
 */
@Builder(toBuilder = true)
record Prize(String link, String page, int item, List<ItemHolder> price) {
    static final List<Prize> ALL = List.of(
            Prize.builder()
                    .link("20")
                    .page("30232-24a.html")
                    .item(206) // Demon's Staff
                    .price(List.of(
                            Coin.BELETHS_BLOOD_DRAGON.times(1), Coin.SILVER_DRAGON.times(1), Coin.GOLD_WYRM.times(13)))
                    .build(),
            Prize.builder()
                    .link("21")
                    .page("30232-24b.html")
                    .item(233) // Dark Screamer
                    .price(List.of(
                            Coin.BELETHS_GOLD_DRAGON.times(1),
                            Coin.BLOOD_DRAGON.times(1),
                            Coin.SILVER_DRYAD.times(1),
                            Coin.GOLD_GIANT.times(1)))
                    .build(),
            Prize.builder()
                    .link("22")
                    .page("30232-24c.html")
                    .item(303) // Widow Maker
                    .price(List.of(
                            Coin.BELETHS_SILVER_DRAGON.times(1),
                            Coin.GOLD_DRAGON.times(1),
                            Coin.BLOOD_SUCCUBUS.times(1),
                            Coin.BLOOD_BASILISK.times(2)))
                    .build(),
            Prize.builder()
                    .link("23")
                    .page("30232-24d.html")
                    .item(132) // Sword of Limit
                    .price(List.of(
                            Coin.GOLD_DRAGON.times(1),
                            Coin.SILVER_DRAGON.times(1),
                            Coin.BLOOD_DRAGON.times(1),
                            Coin.SILVER_UNDINE.times(1)))
                    .build(),
            Prize.builder()
                    .link("24")
                    .page("30232-24e.html")
                    .item(2435) // Demon's Boots
                    .price(List.of(Coin.MANAKS_GOLD_GIANT.times(1)))
                    .build(),
            Prize.builder()
                    .link("25")
                    .page("30232-24f.html")
                    .item(472) // Demon's Stockings
                    .price(List.of(Coin.MANAKS_SILVER_DRYAD.times(1), Coin.SILVER_DRYAD.times(1)))
                    .build(),
            Prize.builder()
                    .link("26")
                    .page("30232-24g.html")
                    .item(2459) // Demon's Gloves
                    .price(List.of(Coin.MANAKS_GOLD_GIANT.times(1)))
                    .build(),
            Prize.builder()
                    .link("27")
                    .page("30232-24h.html")
                    .item(2414) // Full Plate Helmet
                    .price(List.of(
                            Coin.MANAKS_BLOOD_WEREWOLF.times(1), Coin.GOLD_GIANT.times(1), Coin.GOLD_WYRM.times(1)))
                    .build(),
            Prize.builder()
                    .link("28")
                    .page("30232-24i.html")
                    .item(852) // Moonstone Earring
                    .price(List.of(
                            Coin.NIAS_BLOOD_MEDUSA.times(2),
                            Coin.GOLD_DRAKE.times(2),
                            Coin.BLOOD_DREVANUL.times(2),
                            Coin.GOLD_KNIGHT.times(3)))
                    .build(),
            Prize.builder()
                    .link("29")
                    .page("30232-24j.html")
                    .item(855) // Nassen's Earring
                    .price(List.of(
                            Coin.NIAS_BLOOD_MEDUSA.times(7),
                            Coin.GOLD_KNIGHT.times(5),
                            Coin.BLOOD_DREVANUL.times(5),
                            Coin.SILVER_GOLEM.times(5)))
                    .build(),
            Prize.builder()
                    .link("30")
                    .page("30232-24k.html")
                    .item(886) // Ring of Seal
                    .price(List.of(
                            Coin.NIAS_GOLD_WYVERN.times(5),
                            Coin.SILVER_GOLEM.times(4),
                            Coin.GOLD_DRAKE.times(4),
                            Coin.BLOOD_DREVANUL.times(4)))
                    .build(),
            Prize.builder()
                    .link("31")
                    .page("30232-24l.html")
                    .item(916) // Necklace of Protection
                    .price(List.of(
                            Coin.NIAS_SILVER_FAIRY.times(5),
                            Coin.SILVER_FAIRY.times(3),
                            Coin.GOLD_KNIGHT.times(3),
                            Coin.BLOOD_DREVANUL.times(3)))
                    .build());
}
