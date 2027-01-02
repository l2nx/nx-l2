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
package app.l2nx.highfive.scripts.custom.events;

import app.l2nx.highfive.entity.actor.Player;

/** What a game of the arena does of its own in the course of {@link ArenaEvents}. */
public interface ArenaGame {
    /** The fight has begun. */
    default void begun(ArenaMatch match) {}

    /** @param killer {@code null} for nobody and for somebody who is not of this match */
    default void died(ArenaMatch match, Player dead, Player killer) {}

    /**
     * The player is still in the match.
     *
     * @param idle whether they are put out for doing nothing; else they leave the game
     */
    default void leaving(ArenaMatch match, Player player, boolean idle) {}

    /** The fight is over, or a game master has ended the match in the arena. Everybody is still there. */
    default void over(ArenaMatch match) {}
}
