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
package app.l2nx.highfive.petition;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import org.jspecify.annotations.Nullable;

/** Whoever has been consulted may rate their game master, once for one consultation. */
public final class PetitionRatings {
    private static final ComponentKey<Awaited> AWAITED = ComponentKey.of(Awaited.class);

    private PetitionRatings() {}

    private record Awaited(int gameMasterId) {}

    public static void await(Player player, Player gameMaster) {
        AWAITED.attach(player, new Awaited(gameMaster.getObjectId()));
    }

    /** @return {@code null} when no consultation is left to rate */
    public static @Nullable Integer whomToRate(Player player) {
        final Awaited awaited = AWAITED.get(player);
        return awaited == null ? null : awaited.gameMasterId();
    }

    public static void rated(Player player) {
        AWAITED.detach(player);
    }
}
