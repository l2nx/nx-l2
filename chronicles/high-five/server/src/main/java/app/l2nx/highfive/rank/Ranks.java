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
package app.l2nx.highfive.rank;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** Who is a noble and who a hero. */
public final class Ranks {
    private static final ComponentKey<Rank> RANK = ComponentKey.of(Rank.class);

    private Ranks() {}

    private record Rank(boolean noble, boolean hero) {}

    public static boolean isNoble(Player player) {
        final Rank rank = RANK.get(player);
        return (rank != null) && rank.noble();
    }

    public static boolean isHero(Player player) {
        final Rank rank = RANK.get(player);
        return (rank != null) && rank.hero();
    }

    /** The state alone: whoever makes a noble or a hero goes by {@code RankChanges}, for the skills of the rank. */
    public static void keep(Player player, boolean noble, boolean hero) {
        if (noble || hero) {
            RANK.attach(player, new Rank(noble, hero));
        } else {
            RANK.detach(player);
        }
    }
}
