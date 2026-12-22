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
package app.l2nx.highfive.entity.actor.holders.player;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import java.util.function.BooleanSupplier;

/**
 * An offer to be summoned to the place where the summoner stood.
 *
 * @param until game time in milliseconds, as long as the client shows the question
 * @param allowed what the summoned player must still satisfy when the answer comes
 */
public record SummonRequestHolder(int summonerId, Location place, long until, BooleanSupplier allowed) {
    public static final int ANSWER_MILLIS = 30_000;

    public static SummonRequestHolder of(Player summoner, BooleanSupplier allowed) {
        return new SummonRequestHolder(
                summoner.getObjectId(), summoner.getLocation(), ClockBridge.gameMillis() + ANSWER_MILLIS, allowed);
    }

    public boolean admits(int answeredSummonerId) {
        return (answeredSummonerId == summonerId) && (ClockBridge.gameMillis() < until) && allowed.getAsBoolean();
    }
}
