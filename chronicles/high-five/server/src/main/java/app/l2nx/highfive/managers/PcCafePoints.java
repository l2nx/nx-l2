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
package app.l2nx.highfive.managers;

import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** The PC cafe points a character has collected. */
public final class PcCafePoints {
    private static final ComponentKey<Collected> COLLECTED = ComponentKey.of(Collected.class);

    private PcCafePoints() {}

    private record Collected(int points) {}

    public static int of(Player player) {
        final Collected collected = COLLECTED.get(player);
        return collected == null ? 0 : collected.points();
    }

    /** Never below none nor above the most a character may have. */
    public static void set(Player player, int count) {
        final int points = Math.clamp(count, 0, PremiumSystemConfig.PC_CAFE_MAX_POINTS);
        if (points == 0) {
            COLLECTED.detach(player);
        } else {
            COLLECTED.attach(player, new Collected(points));
        }
    }
}
