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
package app.l2nx.highfive.itemauction;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** The open window of an auction asks for news every second. */
public final class AuctionNews {
    private static final ComponentKey<Asked> ASKED = ComponentKey.of(Asked.class);
    private static final int LONGEST_PAUSE_MILLIS = 2_000;

    private AuctionNews() {}

    private record Asked(long atMillis) {}

    public static void asked(Player player) {
        ASKED.attach(player, new Asked(ClockBridge.gameMillis()));
    }

    /** The window is open at the client. */
    public static boolean isFollowedBy(Player player) {
        final Asked asked = ASKED.get(player);
        return (asked != null) && ((ClockBridge.gameMillis() - asked.atMillis()) < LONGEST_PAUSE_MILLIS);
    }
}
