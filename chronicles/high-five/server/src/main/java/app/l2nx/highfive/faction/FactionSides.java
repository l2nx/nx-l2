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
package app.l2nx.highfive.faction;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.model.Faction;
import org.jspecify.annotations.Nullable;

/** The side a player has taken in the faction system, which is off out of the box. */
public final class FactionSides {
    private static final ComponentKey<Side> SIDE = ComponentKey.of(Side.class);

    private FactionSides() {}

    private record Side(Faction faction) {}

    public static void join(Player player, Faction faction) {
        SIDE.attach(player, new Side(faction));
    }

    /** @return {@code null} for who has taken no side */
    public static @Nullable Faction of(Player player) {
        final Side side = SIDE.get(player);
        return side == null ? null : side.faction();
    }

    public static boolean isGood(Player player) {
        return of(player) == Faction.GOOD;
    }

    public static boolean isEvil(Player player) {
        return of(player) == Faction.EVIL;
    }

    /** Never two who have taken no side. */
    public static boolean areOnOneSide(Player one, Player other) {
        final Faction side = of(one);
        return (side != null) && (side == of(other));
    }

    /** Who has taken no side opposes nobody. */
    public static boolean areOpposed(Player one, Player other) {
        final Faction side = of(one);
        final Faction otherSide = of(other);
        return (side != null) && (otherSide != null) && (side != otherSide);
    }
}
