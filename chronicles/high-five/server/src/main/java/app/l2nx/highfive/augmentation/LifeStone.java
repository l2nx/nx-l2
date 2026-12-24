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
package app.l2nx.highfive.augmentation;

import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * What a life stone is good for.
 *
 * @param level the higher, the stronger the options, and the higher the level a player needs
 */
public record LifeStone(Grade grade, int level) {
    /** By {@link #level}. */
    private static final int[] PLAYER_LEVELS = {46, 49, 52, 55, 58, 61, 64, 67, 70, 76, 80, 82, 84, 85};

    static final Map<Integer, LifeStone> BY_TEMPLATE = byTemplate();

    /** @return {@code null} for an item that is no life stone */
    public static @Nullable LifeStone of(int itemTemplateId) {
        return BY_TEMPLATE.get(itemTemplateId);
    }

    int playerLevel() {
        return PLAYER_LEVELS[level];
    }

    private static Map<Integer, LifeStone> byTemplate() {
        final Map<Integer, LifeStone> stones = new HashMap<>();
        for (int level = 0; level < 10; level++) {
            for (Grade grade : Grade.OF_WEAPONS) {
                stones.put(8_723 + (10 * grade.ordinal()) + level, new LifeStone(grade, level));
            }
        }
        ofEachGrade(stones, 9_573, 10);
        ofEachGrade(stones, 10_483, 11);
        ofEachGrade(stones, 14_166, 12);
        ofEachGrade(stones, 16_160, 13);
        ofEachGrade(stones, 16_164, 13);

        for (int level = 0; level < 10; level++) {
            stones.put(12_754 + level, new LifeStone(Grade.JEWELRY, level));
        }
        for (int level = 0; level < 12; level++) {
            stones.put(12_840 + level, new LifeStone(Grade.JEWELRY, level));
        }
        stones.put(12_821, new LifeStone(Grade.JEWELRY, 10));
        stones.put(12_822, new LifeStone(Grade.JEWELRY, 11));
        stones.put(14_008, new LifeStone(Grade.JEWELRY, 12));
        stones.put(16_177, new LifeStone(Grade.JEWELRY, 13));
        stones.put(16_178, new LifeStone(Grade.JEWELRY, 13));
        return stones;
    }

    private static void ofEachGrade(Map<Integer, LifeStone> stones, int first, int level) {
        for (Grade grade : Grade.OF_WEAPONS) {
            stones.put(first + grade.ordinal(), new LifeStone(grade, level));
        }
    }

    public enum Grade {
        NONE,
        MID,
        HIGH,
        TOP,
        /** Of rings, earrings and necklaces; the others are of weapons. */
        JEWELRY;

        private static final Grade[] OF_WEAPONS = {NONE, MID, HIGH, TOP};
    }
}
