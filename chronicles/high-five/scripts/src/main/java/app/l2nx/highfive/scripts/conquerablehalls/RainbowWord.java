/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import java.util.List;
import lombok.RequiredArgsConstructor;

/** The words of the games in Rainbow Springs, put together of letters that are items. */
@RequiredArgsConstructor
public enum RainbowWord {
    BABYDUCK(true),
    ALBATROS(true),
    PELICAN(true),
    KINGFISHER(true),
    CYGNUS(true),
    TRITON(true),
    RAINBOW(false),
    SPRING(false);

    private static final int LETTER_A = 8035;
    /** Of the items from there on; 8044 is none. */
    private static final String LETTERS = "ABCDEFGHI_KLNOPRSTUWY";

    private static final int NECTAR = 8030;
    private static final int MINERAL_WATER = 8031;
    private static final int WATER = 8032;
    private static final int SULFUR = 8033;

    /** For most words, else each of the others is given more often than nectar. */
    private final boolean mostlyNectar;

    public List<ItemHolder> letters() {
        return name().chars()
                .distinct()
                .mapToObj(letter -> new ItemHolder(
                        itemOf(letter),
                        name().chars().filter(other -> other == letter).count()))
                .toList();
    }

    private static int itemOf(int letter) {
        return LETTER_A + LETTERS.indexOf(letter);
    }

    /** @param roll of a hundred */
    static int letterOfAChest(int roll) {
        final String inChests = LETTERS.replace("_", "");
        return itemOf(inChests.charAt(Math.max(0, roll - 1) / 5));
    }

    /** What the yeti gives for the word. */
    public int drink() {
        return drink(ClockBridge.random().nextInt(100));
    }

    /** @param roll of a hundred */
    int drink(int roll) {
        if (roll < (mostlyNectar ? 70 : 10)) {
            return NECTAR;
        }
        if (roll < (mostlyNectar ? 80 : 40)) {
            return MINERAL_WATER;
        }
        return roll < (mostlyNectar ? 90 : 70) ? WATER : SULFUR;
    }
}
