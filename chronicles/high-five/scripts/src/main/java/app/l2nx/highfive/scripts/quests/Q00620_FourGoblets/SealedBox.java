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
package app.l2nx.highfive.scripts.quests.Q00620_FourGoblets;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import lombok.Builder;

/** What the sealed boxes of the Four Sepulchers have inside. */
final class SealedBox {
    private static final int THOUSAND = 1000;

    /** A box is of one of these kinds, each as likely as the others, and has each find of its kind with the chance of that find. */
    private static final List<List<Find>> KINDS = List.of(
            List.of(Find.builder()
                    .boxesOfThousand(THOUSAND)
                    .itemsBelow(below(Map.entry(THOUSAND, Items.adena(10_000))))
                    .build()),
            List.of(
                    Find.builder()
                            .boxesOfThousand(848)
                            .itemsBelow(below(
                                    Map.entry(43, Items.item(1884, 42)), // Cord
                                    Map.entry(66, Items.item(1895, 36)), // Metallic Fiber
                                    Map.entry(184, Items.item(1876, 4)), // Mithril Ore
                                    Map.entry(250, Items.item(1881, 6)), // Coarse Bone Powder
                                    Map.entry(287, Items.item(5549, 8)), // Metallic Thread
                                    Map.entry(484, Items.item(1874, 1)), // Oriharukon Ore
                                    Map.entry(681, Items.item(1889, 1)), // Compound Braid
                                    Map.entry(799, Items.item(1877, 1)), // Adamantite Nugget
                                    Map.entry(902, Items.item(1894, 1)), // Crafted Leather
                                    Map.entry(1000, Items.item(4043, 1)))) // Asofe
                            .build(),
                    Find.builder()
                            .boxesOfThousand(323)
                            .itemsBelow(below(
                                    Map.entry(335, Items.item(1888, 1)), // Synthetic Cokes
                                    Map.entry(556, Items.item(4040, 1)), // Mold Lubricant
                                    Map.entry(725, Items.item(1890, 1)), // Mithril Alloy
                                    Map.entry(872, Items.item(5550, 1)), // Durable Metal Plate
                                    Map.entry(962, Items.item(1893, 1)), // Oriharukon
                                    Map.entry(986, Items.item(4046, 1)), // Maestro Anvil Lock
                                    Map.entry(1000, Items.item(4048, 1)))) // Maestro Mold
                            .build()),
            List.of(
                    Find.builder()
                            .boxesOfThousand(847)
                            .itemsBelow(below(
                                    Map.entry(148, Items.item(1878, 8)), // Braided Hemp
                                    Map.entry(175, Items.item(1882, 24)), // Leather
                                    Map.entry(273, Items.item(1879, 4)), // Cokes
                                    Map.entry(322, Items.item(1880, 6)), // Steel
                                    Map.entry(357, Items.item(1885, 6)), // High Grade Suede
                                    Map.entry(554, Items.item(1875, 1)), // Stone of Purity
                                    Map.entry(685, Items.item(1883, 1)), // Steel Mold
                                    Map.entry(803, Items.item(5220, 1)), // Metal Hardener
                                    Map.entry(901, Items.item(4039, 1)), // Mold Glue
                                    Map.entry(1000, Items.item(4044, 1)))) // Thons
                            .build(),
                    Find.builder()
                            .boxesOfThousand(251)
                            .itemsBelow(below(
                                    Map.entry(350, Items.item(1887, 1)), // Varnish of Purity
                                    Map.entry(587, Items.item(4042, 1)), // Enria
                                    Map.entry(798, Items.item(1886, 1)), // Silver Mold
                                    Map.entry(922, Items.item(4041, 1)), // Mold Hardener
                                    Map.entry(966, Items.item(1892, 1)), // Blacksmith's Frames
                                    Map.entry(996, Items.item(1891, 1)), // Artisan's Frames
                                    Map.entry(1000, Items.item(4047, 1)))) // Craftsman Mold
                            .build()),
            List.of(
                    Find.builder()
                            .boxesOfThousand(31)
                            .itemsBelow(below(
                                    Map.entry(223, Items.item(730, 1)), // Scroll: Enchant Armor (A)
                                    Map.entry(893, Items.item(948, 1)), // Scroll: Enchant Armor (B)
                                    Map.entry(1000, Items.item(960, 1)))) // Scroll: Enchant Armor (S)
                            .build(),
                    Find.builder()
                            .boxesOfThousand(5)
                            .itemsBelow(below(
                                    Map.entry(202, Items.item(729, 1)), // Scroll: Enchant Weapon (A)
                                    Map.entry(928, Items.item(947, 1)), // Scroll: Enchant Weapon (B)
                                    Map.entry(1000, Items.item(959, 1)))) // Scroll: Enchant Weapon (S)
                            .build()),
            List.of(
                    Find.builder()
                            .boxesOfThousand(329)
                            .itemsBelow(below(
                                    Map.entry(88, Items.item(6698, 1)), // Sealed Tateossian Earring Part
                                    Map.entry(185, Items.item(6699, 1)), // Sealed Tateossian Ring Gem
                                    Map.entry(238, Items.item(6700, 1)), // Sealed Tateossian Necklace Chain
                                    Map.entry(262, Items.item(6701, 1)), // Sealed Imperial Crusader Breastplate Part
                                    Map.entry(292, Items.item(6702, 1)), // Sealed Imperial Crusader Gaiters Pattern
                                    Map.entry(356, Items.item(6703, 1)), // Sealed Imperial Crusader Gauntlets Design
                                    Map.entry(420, Items.item(6704, 1)), // Sealed Imperial Crusader Boots Design
                                    Map.entry(482, Items.item(6705, 1)), // Sealed Imperial Crusader Shield Part
                                    Map.entry(554, Items.item(6706, 1)), // Sealed Imperial Crusader Helmet Pattern
                                    Map.entry(576, Items.item(6707, 1)), // Sealed Draconic Leather Armor Part
                                    Map.entry(640, Items.item(6708, 1)), // Sealed Draconic Leather Gloves Fabric
                                    Map.entry(704, Items.item(6709, 1)), // Sealed Draconic Leather Boots Design
                                    Map.entry(777, Items.item(6710, 1)), // Sealed Draconic Leather Helmet Pattern
                                    Map.entry(799, Items.item(6711, 1)), // Sealed Major Arcana Robe Part
                                    Map.entry(863, Items.item(6712, 1)), // Sealed Major Arcana Gloves Fabric
                                    Map.entry(927, Items.item(6713, 1)), // Sealed Major Arcana Boots Design
                                    Map.entry(1000, Items.item(6714, 1)))) // Sealed Major Arcana Circlet Pattern
                            .build(),
                    Find.builder()
                            .boxesOfThousand(54)
                            .itemsBelow(below(
                                    Map.entry(100, Items.item(6688, 1)), // Forgotten Blade Edge
                                    Map.entry(198, Items.item(6689, 1)), // Basalt Battlehammer Head
                                    Map.entry(298, Items.item(6690, 1)), // Imperial Staff Head
                                    Map.entry(398, Items.item(6691, 1)), // Angel Slayer Blade
                                    Map.entry(499, Items.item(7579, 1)), // Draconic Bow Shaft
                                    Map.entry(601, Items.item(6693, 1)), // Dragon Hunter Axe Blade
                                    Map.entry(703, Items.item(6694, 1)), // Saint Spear Blade
                                    Map.entry(801, Items.item(6695, 1)), // Demon Splinter Blade
                                    Map.entry(902, Items.item(6696, 1)), // Heaven's Divider Edge
                                    Map.entry(1000, Items.item(6697, 1)))) // Arcana Mace Head
                            .build()));

    /**
     * One of several items.
     *
     * @param boxesOfThousand how many boxes of the kind have it
     * @param itemsBelow the item for a draw out of a thousand below the number
     */
    @Builder(toBuilder = true)
    private record Find(int boxesOfThousand, NavigableMap<Integer, ItemHolder> itemsBelow) {}

    private SealedBox() {}

    /** @return nothing for an empty box, two things at most */
    static List<ItemHolder> drawTreasure() {
        final RandomGenerator random = ClockBridge.random();
        final List<ItemHolder> treasure = new ArrayList<>();
        for (Find find : KINDS.get(random.nextInt(KINDS.size()))) {
            if (random.nextInt(THOUSAND) < find.boxesOfThousand()) {
                treasure.add(
                        find.itemsBelow().higherEntry(random.nextInt(THOUSAND)).getValue());
            }
        }
        return treasure;
    }

    @SafeVarargs
    private static NavigableMap<Integer, ItemHolder> below(Map.Entry<Integer, ItemHolder>... items) {
        return new TreeMap<>(Map.ofEntries(items));
    }
}
