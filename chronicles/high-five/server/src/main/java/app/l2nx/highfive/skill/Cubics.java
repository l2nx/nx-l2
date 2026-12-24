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
import app.l2nx.highfive.entity.actor.instance.Cubic;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrays;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** The cubics around a player, at most one of a kind. */
public final class Cubics {
    private static final ComponentKey<Around> AROUND = ComponentKey.of(Around.class);

    private Cubics() {}

    private static final class Around {
        /** By their ids, the oldest first. */
        private final Int2ObjectLinkedOpenHashMap<Cubic> cubics = new Int2ObjectLinkedOpenHashMap<>();

        private int limit = 1;
    }

    /** A copy, in the order of their ids. */
    public static List<Cubic> of(Player player) {
        final Around around = AROUND.get(player);
        // Asked at every blow, and most players have none.
        return around == null || around.cubics.isEmpty()
                ? List.of()
                : around.cubics.values().stream()
                        .sorted(Comparator.comparingInt(Cubic::getId))
                        .toList();
    }

    /** In ascending order, as the client is told them. */
    public static int[] idsOf(Player player) {
        final Around around = AROUND.get(player);
        if (around == null) {
            return IntArrays.EMPTY_ARRAY;
        }
        final int[] ids = around.cubics.keySet().toIntArray();
        Arrays.sort(ids);
        return ids;
    }

    /** Those already there stay, however many. */
    public static void setLimit(Player player, int limit) {
        around(player).limit = limit;
    }

    /** It takes the place of the one of its kind, or of the oldest when there is no room. */
    public static void summon(Player player, Cubic cubic) {
        final Around around = around(player);
        final Cubic sameKind = around.cubics.remove(cubic.getId());
        if (sameKind != null) {
            end(sameKind);
        } else {
            while (!around.cubics.isEmpty() && (around.cubics.size() >= around.limit)) {
                end(around.cubics.removeFirst());
            }
        }
        around.cubics.put(cubic.getId(), cubic);
        player.broadcastUserInfo();
    }

    public static void dismiss(Cubic cubic) {
        dismiss(cubic.getOwner(), cubic::equals);
    }

    public static void dismissAll(Player player) {
        dismiss(player, _ -> true);
    }

    public static void dismissThoseOfOthers(Player player) {
        dismiss(player, Cubic::givenByOther);
    }

    private static void dismiss(Player player, Predicate<Cubic> which) {
        if (drop(player, which)) {
            player.broadcastUserInfo();
        }
    }

    /** Nobody is told. */
    public static void dropAll(Player player) {
        drop(player, _ -> true);
    }

    private static boolean drop(Player player, Predicate<Cubic> which) {
        final Around around = AROUND.get(player);
        return (around != null)
                && around.cubics.values().removeIf(cubic -> {
                    if (!which.test(cubic)) {
                        return false;
                    }
                    end(cubic);
                    return true;
                });
    }

    private static void end(Cubic cubic) {
        cubic.stopAction();
        cubic.cancelDisappear();
    }

    private static Around around(Player player) {
        Around around = AROUND.get(player);
        if (around == null) {
            around = new Around();
            AROUND.attach(player, around);
        }
        return around;
    }
}
