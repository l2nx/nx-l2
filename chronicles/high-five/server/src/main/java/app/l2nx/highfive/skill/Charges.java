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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** The force a fighter gathers for its skills. */
public final class Charges {
    private static final ComponentKey<HeldCount> KEY = ComponentKey.of(HeldCount.class);

    private Charges() {}

    public static int of(Player player) {
        return HeldCounts.of(player, KEY);
    }

    /** @param max of the skill that adds them */
    public static void add(Player player, int count, int max) {
        if (of(player) >= max) {
            player.tell(MessageKey.YOUR_FORCE_HAS_REACHED_MAXIMUM_CAPACITY);
            return;
        }

        final int charges = Math.min(of(player) + count, max);
        set(player, charges);
        player.tell(
                charges == max
                        ? MessageShown.of(MessageKey.YOUR_FORCE_HAS_REACHED_MAXIMUM_CAPACITY)
                        : MessageShown.builder(MessageKey.YOUR_FORCE_HAS_INCREASED_TO_LEVEL_S1)
                                .number(charges)
                                .build());
        player.showStatusIcons();
    }

    /** Takes nothing of a player who has fewer. */
    public static void spend(Player player, int count) {
        if (of(player) < count) {
            return;
        }
        set(player, of(player) - count);
        player.showStatusIcons();
    }

    public static void clear(Player player) {
        drop(player);
        player.showStatusIcons();
    }

    /** The client is not told. */
    public static void drop(Player player) {
        HeldCounts.drop(player, KEY);
    }

    private static void set(Player player, int count) {
        HeldCounts.set(player, KEY, count, () -> clear(player));
    }
}
