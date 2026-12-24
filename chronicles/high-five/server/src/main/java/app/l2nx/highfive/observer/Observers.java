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
package app.l2nx.highfive.observer;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import org.jspecify.annotations.Nullable;

/**
 * Who watches a fight from outside, and the place they have left for it. A save stores that place, so the next login
 * begins there.
 */
public final class Observers {
    private static final ComponentKey<Watching> WATCHING = ComponentKey.of(Watching.class);

    private Observers() {}

    private record Watching(int x, int y, int z) {}

    /** The state alone, with the place the player stands at now as the one to come back to. */
    public static void begin(Player player) {
        WATCHING.attach(player, new Watching(player.getX(), player.getY(), player.getZ()));
    }

    public static void end(Player player) {
        WATCHING.detach(player);
    }

    public static boolean isObserver(Player player) {
        return WATCHING.get(player) != null;
    }

    /** @return {@code null} for who watches nothing */
    public static @Nullable Location placeOf(Player player) {
        final Watching watching = WATCHING.get(player);
        return watching == null ? null : new Location(watching.x(), watching.y(), watching.z());
    }
}
