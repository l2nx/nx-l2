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
package app.l2nx.highfive.freight;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.Collections;
import java.util.Map;

/** The other characters of the account, to whom a player may send freight: their names by their handles. */
public final class FreightReceivers {
    private static final ComponentKey<Others> OTHERS = ComponentKey.of(Others.class);

    private FreightReceivers() {}

    private record Others(Int2ObjectLinkedOpenHashMap<String> names) {}

    public static void add(Player player, int handle, String name) {
        Others others = OTHERS.get(player);
        if (others == null) {
            others = new Others(new Int2ObjectLinkedOpenHashMap<>());
            OTHERS.attach(player, others);
        }
        others.names().put(handle, name);
    }

    /** The character has been deleted. */
    public static void forget(Player player, int handle) {
        final Others others = OTHERS.get(player);
        if (others != null) {
            others.names().remove(handle);
        }
    }

    /** In the order in which they were created. */
    public static Map<Integer, String> of(Player player) {
        final Others others = OTHERS.get(player);
        return others == null
                ? Map.of()
                : Collections.unmodifiableMap(new Int2ObjectLinkedOpenHashMap<>(others.names()));
    }
}
