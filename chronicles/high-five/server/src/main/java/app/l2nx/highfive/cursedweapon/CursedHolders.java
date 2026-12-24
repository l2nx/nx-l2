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
package app.l2nx.highfive.cursedweapon;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** Who holds a cursed weapon, and which one. */
public final class CursedHolders {
    private static final int NONE = 0;
    private static final ComponentKey<Held> HELD = ComponentKey.of(Held.class);

    private CursedHolders() {}

    private record Held(int itemTemplateId) {}

    public static void take(Player player, int itemTemplateId) {
        HELD.attach(player, new Held(itemTemplateId));
    }

    public static void lose(Player player) {
        HELD.detach(player);
    }

    public static boolean isHolder(Player player) {
        return HELD.get(player) != null;
    }

    /** @return the item template, 0 for who holds none */
    public static int weaponOf(Player player) {
        final Held held = HELD.get(player);
        return held == null ? NONE : held.itemTemplateId();
    }
}
