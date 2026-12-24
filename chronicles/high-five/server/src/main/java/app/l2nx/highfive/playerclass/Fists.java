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
package app.l2nx.highfive.playerclass;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.Weapon;

/** The weapon of who has none in the hand. */
public final class Fists {
    private static final int HUMAN_FIGHTER = 246;

    private Fists() {}

    public static Weapon of(int classId) {
        return (Weapon) ItemData.getInstance().getTemplate(itemOf(classId));
    }

    // Up to the second class, by race; every class of the third and every Kamael strikes as a human fighter.
    static int itemOf(int classId) {
        if (classId <= 9) {
            return HUMAN_FIGHTER;
        }
        if (classId <= 17) {
            return 251; // Human mystic
        }
        if (classId <= 24) {
            return 244; // Elven fighter
        }
        if (classId <= 30) {
            return 249; // Elven mystic
        }
        if (classId <= 37) {
            return 245; // Dark elven fighter
        }
        if (classId <= 43) {
            return 250; // Dark elven mystic
        }
        if (classId <= 48) {
            return 248; // Orc fighter
        }
        if (classId <= 52) {
            return 252; // Orc mystic
        }
        return classId <= 57 ? 247 : HUMAN_FIGHTER; // Dwarf
    }
}
