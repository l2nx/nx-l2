/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.entity.item;

import static app.l2nx.highfive.mechanics.fishing.FishGroup.EASY_SWIFT;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.EASY_UGLY;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.EASY_WIDE;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.FISH_BOX;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.HARD_SWIFT;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.HARD_UGLY;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.HARD_WIDE;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.HS_FISH;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.SWIFT;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.UGLY;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.WIDE;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.mechanics.fishing.FishGroup;
import app.l2nx.highfive.util.DocumentItem;
import java.io.File;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class EtcItemTest {
    private static EtcItem lure(int id) {
        final int first = (id / 100) * 100;
        final DocumentItem document =
                new DocumentItem(new File(String.format("data/stats/items/%05d-%05d.xml", first, first + 99)));
        document.parse();
        return document.getItemList().stream()
                .filter(item -> item.getId() == id)
                .map(EtcItem.class::cast)
                .findFirst()
                .orElseThrow();
    }

    @Nested
    class GetFishGroups {
        @ParameterizedTest(name = "{0} ({1})")
        @MethodSource("oddsInPercent")
        void getFishGroups_shouldKeepTheOddsTheLureHadInCode(String kind, int id, Map<FishGroup, Integer> expected) {
            final Map<FishGroup, Integer> actual = lure(id).getFishGroups();

            assertThat(actual).isEqualTo(expected);
        }

        static Stream<Arguments> oddsInPercent() {
            return Stream.of(
                    Arguments.of("green", 6519, Map.of(SWIFT, 55, WIDE, 20, UGLY, 20, FISH_BOX, 5)),
                    Arguments.of("purple", 6522, Map.of(WIDE, 55, SWIFT, 20, UGLY, 20, FISH_BOX, 5)),
                    Arguments.of("yellow", 6525, Map.of(UGLY, 56, SWIFT, 19, WIDE, 20, FISH_BOX, 5)),
                    Arguments.of("elemental", 7610, Map.of(FISH_BOX, 100)),
                    Arguments.of("green for beginners", 7807, Map.of(EASY_SWIFT, 55, EASY_WIDE, 23, EASY_UGLY, 22)),
                    Arguments.of("purple for beginners", 7808, Map.of(EASY_WIDE, 55, EASY_UGLY, 23, EASY_SWIFT, 22)),
                    Arguments.of("yellow for beginners", 7809, Map.of(EASY_UGLY, 55, EASY_SWIFT, 23, EASY_WIDE, 22)),
                    Arguments.of("prize-winning", 8484, Map.of(WIDE, 34, SWIFT, 33, UGLY, 33)),
                    Arguments.of("prize-winning night", 8485, Map.of(HARD_WIDE, 34, HARD_SWIFT, 33, HARD_UGLY, 33)),
                    Arguments.of("prize-winning novice", 8486, Map.of(EASY_WIDE, 34, EASY_SWIFT, 33, EASY_UGLY, 33)),
                    Arguments.of("green luminous low grade", 8505, Map.of(SWIFT, 55, WIDE, 20, UGLY, 20, FISH_BOX, 5)),
                    Arguments.of("green luminous", 8506, Map.of(HARD_SWIFT, 55, HARD_WIDE, 23, HARD_UGLY, 22)),
                    Arguments.of("purple luminous", 8509, Map.of(HARD_WIDE, 55, HARD_UGLY, 23, HARD_SWIFT, 22)),
                    Arguments.of("yellow luminous", 8512, Map.of(HARD_UGLY, 55, HARD_SWIFT, 23, HARD_WIDE, 22)));
        }

        @Test
        void getFishGroups_shouldRaiseTheTreasureChestChance_whenTheLureIsTheEventBait() {
            final double ordinary = chestChance(lure(6520));

            final double actual = chestChance(lure(6528));

            assertThat(actual).isGreaterThan(ordinary);
        }

        private static double chestChance(EtcItem lure) {
            final Map<FishGroup, Integer> weights = lure.getFishGroups();
            return weights.get(FISH_BOX)
                    / (double) weights.values().stream()
                            .mapToInt(Integer::intValue)
                            .sum();
        }

        @Test
        void getFishGroups_shouldHoldTheHotSpringsFish_whenTheLureIsTheHotSpringsLure() {
            assertThat(lure(8548).getFishGroups()).containsKey(HS_FISH);
        }
    }

    @Nested
    class IsNightLure {
        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({"8484, false", "8485, true", "8486, false", "8496, true", "8504, true", "8505, true", "8513, true"})
        void isNightLure_shouldTellLuminousLuresFromDayLures(int id, boolean expected) {
            assertThat(lure(id).isNightLure()).isEqualTo(expected);
        }
    }
}
