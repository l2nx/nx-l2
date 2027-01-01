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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.EnergySeeds;

import java.util.List;

/** The seeds of Gracia; the Seed of Annihilation has three regions. */
enum Seed {
    INFINITY(13798),
    DESTRUCTION(13867),
    BISTAKON(15535, 22746, 22747, 22748, 22749),
    REPTILIKON(15535, 22754, 22755, 22756),
    COKRAKON(15535, 22760, 22761, 22762);

    private final int find;
    private final List<Integer> monsters;

    Seed(int find, Integer... monsters) {
        this.find = find;
        this.monsters = List.of(monsters);
    }

    /** What is found here for the quest "How to Oppose Evil". */
    int find() {
        return find;
    }

    /** One of them may jump out of a collected energy seed. */
    List<Integer> monsters() {
        return monsters;
    }
}
