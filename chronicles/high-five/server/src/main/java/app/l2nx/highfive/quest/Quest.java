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
package app.l2nx.highfive.quest;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/** What the log of the client and the list of an NPC know of a quest, and the items that leave the player with its end. */
@Getter
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class Quest {
    /** The number the client knows. */
    private final int id;

    /** What links and stored rows call it. */
    private final String name;

    /** The quest whose title the client shows, see {@link #getNpcStringId}. */
    @Getter(AccessLevel.NONE)
    private final int titledAs;

    /** Whether the player may give it up; else its script alone begins and ends it. */
    private final boolean abandonable;

    /** Whether it may be done again after 6:30. */
    @Setter(AccessLevel.PACKAGE)
    private boolean daily;

    @Setter(AccessLevel.PACKAGE)
    private int[] items = {};

    /** The number of the title in the texts of the client. */
    public int getNpcStringId() {
        return titledAs > 10000 ? titledAs - 5000 : titledAs;
    }
}
