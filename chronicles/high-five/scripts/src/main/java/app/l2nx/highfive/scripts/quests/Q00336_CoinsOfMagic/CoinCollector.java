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
import java.util.Optional;
import lombok.Builder;

/**
 * A member of the guild who swaps coins and plays for them.
 *
 * @param level of the membership, from 3 up to 1; members of a lower level than this get nothing here
 * @param wares in the order of the list the collector shows
 */
@Builder(toBuilder = true)
record CoinCollector(int npc, int level, List<Ware> wares) {
    private static final int FEWEST_TRIES = 2;

    static final List<CoinCollector> ALL = List.of(
            CoinCollector.builder()
                    .npc(30078) // Pano
                    .level(1)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.BLOOD_DRAGON)
                                    .swappedFor(List.of(Coin.BLOOD_BASILISK, Coin.BLOOD_SUCCUBUS))
                                    .each(5)
                                    .staked(List.of(Coin.BLOOD_BASILISK))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_DRAGON)
                                    .swappedFor(List.of(Coin.SILVER_DRYAD, Coin.SILVER_UNDINE))
                                    .each(5)
                                    .staked(List.of(Coin.SILVER_DRYAD))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.GOLD_DRAGON)
                                    .swappedFor(List.of(Coin.GOLD_GIANT, Coin.GOLD_WYRM))
                                    .each(5)
                                    .staked(List.of(Coin.GOLD_GIANT))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BELETHS_SILVER_DRAGON)
                                    .swappedFor(List.of(Coin.SILVER_DRYAD, Coin.SILVER_UNDINE))
                                    .each(10)
                                    .staked(List.of(Coin.SILVER_DRYAD, Coin.SILVER_UNDINE))
                                    .stakes(List.of(4, 8, 9))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30092) // Collob
                    .level(1)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.BLOOD_DRAGON)
                                    .swappedFor(List.of(Coin.BLOOD_BASILISK, Coin.BLOOD_SUCCUBUS))
                                    .each(5)
                                    .staked(List.of(Coin.BLOOD_SUCCUBUS))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_DRAGON)
                                    .swappedFor(List.of(Coin.SILVER_DRYAD, Coin.SILVER_UNDINE))
                                    .each(5)
                                    .staked(List.of(Coin.SILVER_UNDINE))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.GOLD_DRAGON)
                                    .swappedFor(List.of(Coin.GOLD_GIANT, Coin.GOLD_WYRM))
                                    .each(5)
                                    .staked(List.of(Coin.GOLD_WYRM))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BELETHS_GOLD_DRAGON)
                                    .swappedFor(List.of(Coin.GOLD_GIANT, Coin.GOLD_WYRM))
                                    .each(10)
                                    .staked(List.of(Coin.GOLD_WYRM, Coin.GOLD_GIANT))
                                    .stakes(List.of(4, 8, 9))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30165) // Ralford
                    .level(2)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.GOLD_WYRM)
                                    .swappedFor(List.of(Coin.GOLD_DRAKE, Coin.GOLD_KNIGHT))
                                    .each(5)
                                    .staked(List.of(Coin.GOLD_DRAKE))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_DRYAD)
                                    .swappedFor(List.of(Coin.SILVER_GOLEM, Coin.SILVER_FAIRY))
                                    .each(5)
                                    .staked(List.of(Coin.SILVER_FAIRY))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_UNDINE)
                                    .swappedFor(List.of(Coin.SILVER_GOLEM, Coin.SILVER_FAIRY))
                                    .each(5)
                                    .staked(List.of(Coin.SILVER_GOLEM))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.MANAKS_BLOOD_WEREWOLF)
                                    .swappedFor(List.of(Coin.BLOOD_WEREWOLF, Coin.BLOOD_DREVANUL))
                                    .each(10)
                                    .staked(List.of(Coin.BLOOD_WEREWOLF, Coin.BLOOD_DREVANUL))
                                    .stakes(List.of(3, 7, 9))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30183) // Hagger
                    .level(3)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.GOLD_DRAKE)
                                    .swappedFor(List.of(Coin.GOLD_WYVERN))
                                    .each(10)
                                    .staked(List.of(Coin.GOLD_WYVERN))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_GOLEM)
                                    .swappedFor(List.of(Coin.SILVER_UNICORN))
                                    .each(10)
                                    .staked(List.of(Coin.SILVER_UNICORN))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BLOOD_WEREWOLF)
                                    .swappedFor(List.of(Coin.BLOOD_MEDUSA))
                                    .each(10)
                                    .staked(List.of(Coin.BLOOD_MEDUSA))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.NIAS_SILVER_FAIRY)
                                    .swappedFor(List.of(Coin.SILVER_UNICORN))
                                    .each(20)
                                    .staked(List.of(Coin.SILVER_UNICORN))
                                    .stakes(List.of(8, 16, 18))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30200) // Stan
                    .level(2)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.GOLD_GIANT)
                                    .swappedFor(List.of(Coin.GOLD_KNIGHT, Coin.GOLD_DRAKE))
                                    .each(5)
                                    .staked(List.of(Coin.GOLD_KNIGHT))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BLOOD_BASILISK)
                                    .swappedFor(List.of(Coin.BLOOD_WEREWOLF, Coin.BLOOD_DREVANUL))
                                    .each(5)
                                    .staked(List.of(Coin.BLOOD_WEREWOLF))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_DRYAD)
                                    .swappedFor(List.of(Coin.SILVER_FAIRY, Coin.SILVER_GOLEM))
                                    .each(5)
                                    .staked(List.of(Coin.SILVER_FAIRY))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.MANAKS_SILVER_DRYAD)
                                    .swappedFor(List.of(Coin.SILVER_FAIRY, Coin.SILVER_GOLEM))
                                    .each(10)
                                    .staked(List.of(Coin.SILVER_FAIRY, Coin.SILVER_GOLEM))
                                    .stakes(List.of(3, 7, 9))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30673) // Lorain
                    .level(3)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.GOLD_KNIGHT)
                                    .swappedFor(List.of(Coin.GOLD_WYVERN))
                                    .each(10)
                                    .staked(List.of(Coin.GOLD_WYVERN))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_GOLEM)
                                    .swappedFor(List.of(Coin.SILVER_UNICORN))
                                    .each(10)
                                    .staked(List.of(Coin.SILVER_UNICORN))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BLOOD_DREVANUL)
                                    .swappedFor(List.of(Coin.BLOOD_MEDUSA))
                                    .each(10)
                                    .staked(List.of(Coin.BLOOD_MEDUSA))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.NIAS_GOLD_WYVERN)
                                    .swappedFor(List.of(Coin.GOLD_WYVERN))
                                    .each(20)
                                    .staked(List.of(Coin.GOLD_WYVERN))
                                    .stakes(List.of(8, 16, 18))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30688) // Duning
                    .level(2)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.GOLD_GIANT)
                                    .swappedFor(List.of(Coin.GOLD_DRAKE, Coin.GOLD_KNIGHT))
                                    .each(5)
                                    .staked(List.of(Coin.GOLD_DRAKE))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BLOOD_SUCCUBUS)
                                    .swappedFor(List.of(Coin.BLOOD_DREVANUL, Coin.BLOOD_WEREWOLF))
                                    .each(5)
                                    .staked(List.of(Coin.BLOOD_DREVANUL))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_UNDINE)
                                    .swappedFor(List.of(Coin.SILVER_GOLEM, Coin.SILVER_FAIRY))
                                    .each(5)
                                    .staked(List.of(Coin.SILVER_GOLEM))
                                    .stakes(List.of(3, 7, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.MANAKS_GOLD_GIANT)
                                    .swappedFor(List.of(Coin.GOLD_KNIGHT, Coin.GOLD_DRAKE))
                                    .each(10)
                                    .staked(List.of(Coin.GOLD_DRAKE, Coin.GOLD_KNIGHT))
                                    .stakes(List.of(3, 7, 9))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30696) // Page
                    .level(3)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.GOLD_KNIGHT)
                                    .swappedFor(List.of(Coin.GOLD_WYVERN))
                                    .each(10)
                                    .staked(List.of(Coin.GOLD_WYVERN))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_FAIRY)
                                    .swappedFor(List.of(Coin.SILVER_UNICORN))
                                    .each(10)
                                    .staked(List.of(Coin.SILVER_UNICORN))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BLOOD_WEREWOLF)
                                    .swappedFor(List.of(Coin.BLOOD_MEDUSA))
                                    .each(10)
                                    .staked(List.of(Coin.BLOOD_MEDUSA))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.NIAS_BLOOD_MEDUSA)
                                    .swappedFor(List.of(Coin.BLOOD_MEDUSA))
                                    .each(20)
                                    .staked(List.of(Coin.BLOOD_MEDUSA))
                                    .stakes(List.of(8, 16, 18))
                                    .build()))
                    .build(),
            CoinCollector.builder()
                    .npc(30847) // Ferris
                    .level(1)
                    .wares(List.of(
                            Ware.builder()
                                    .coin(Coin.BLOOD_DRAGON)
                                    .swappedFor(List.of(Coin.BLOOD_BASILISK, Coin.BLOOD_SUCCUBUS))
                                    .each(5)
                                    .staked(List.of(Coin.BLOOD_BASILISK))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.SILVER_DRAGON)
                                    .swappedFor(List.of(Coin.SILVER_DRYAD, Coin.SILVER_UNDINE))
                                    .each(5)
                                    .staked(List.of(Coin.SILVER_DRYAD))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.GOLD_DRAGON)
                                    .swappedFor(List.of(Coin.GOLD_GIANT, Coin.GOLD_WYRM))
                                    .each(5)
                                    .staked(List.of(Coin.GOLD_GIANT))
                                    .stakes(List.of(4, 8, 9))
                                    .build(),
                            Ware.builder()
                                    .coin(Coin.BELETHS_BLOOD_DRAGON)
                                    .swappedFor(List.of(Coin.BLOOD_BASILISK, Coin.BLOOD_SUCCUBUS))
                                    .each(10)
                                    .staked(List.of(Coin.BLOOD_BASILISK, Coin.BLOOD_SUCCUBUS))
                                    .stakes(List.of(4, 8, 9))
                                    .build()))
                    .build());

    /**
     * @param swappedFor the coins one of these is given for
     * @param each how many of each of them
     * @param staked the coins a player puts up in a game for one of these
     * @param stakes how many of each of them for two, three and four tries
     */
    @Builder(toBuilder = true)
    record Ware(Coin coin, List<Coin> swappedFor, int each, List<Coin> staked, List<Integer> stakes) {
        List<ItemHolder> priceOf(int count) {
            return swappedFor.stream().map(paid -> paid.times(each * count)).toList();
        }

        List<ItemHolder> stakeFor(int tries) {
            return staked.stream()
                    .map(paid -> paid.times(stakes.get(tries - FEWEST_TRIES)))
                    .toList();
        }
    }

    Optional<Ware> wareOf(int coinId) {
        return wares.stream().filter(ware -> ware.coin().getItemId() == coinId).findFirst();
    }
}
