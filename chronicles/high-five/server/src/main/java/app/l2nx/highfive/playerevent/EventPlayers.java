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
package app.l2nx.highfive.playerevent;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;

/** Who has registered for an event of whatever kind, and who is on it. */
public final class EventPlayers {
    private static final ComponentKey<Part> PART = ComponentKey.of(Part.class);
    private static final ComponentKey<Raising> RAISING = ComponentKey.of(Raising.class);
    private static final Part NONE = new Part(false, false, false);

    private EventPlayers() {}

    /** @param solo everybody against everybody, there are no teams */
    private record Part(boolean registered, boolean on, boolean solo) {}

    private record Raising(Runnable raise) {}

    public static void register(Player player) {
        final Part part = of(player);
        put(player, new Part(true, part.on(), part.solo()));
    }

    public static void unregister(Player player) {
        final Part part = of(player);
        put(player, new Part(false, part.on(), part.solo()));
    }

    public static void enter(Player player) {
        put(player, new Part(false, true, false));
    }

    public static void enterSolo(Player player) {
        put(player, new Part(false, true, true));
    }

    public static void leave(Player player) {
        PART.detach(player);
        RAISING.detach(player);
    }

    /** @param raise gets the player up when they pick a way back themselves, until {@link #leave} */
    public static void raiseBy(Player player, Runnable raise) {
        RAISING.attach(player, new Raising(raise));
    }

    /** @return {@code false} when the event does not raise its dead */
    public static boolean raise(Player dead) {
        final Raising raising = RAISING.get(dead);
        if (raising == null) {
            return false;
        }
        raising.raise().run();
        return true;
    }

    /** Also while the player is on the event. */
    public static boolean isRegistered(Player player) {
        final Part part = of(player);
        return part.registered() || part.on();
    }

    /** A servitor is where its owner is. */
    public static boolean isOn(Playable playable) {
        final Player player = playable instanceof Player self ? self : playable.controller();
        return (player != null) && of(player).on();
    }

    public static boolean isSolo(Player player) {
        return of(player).solo();
    }

    private static Part of(Player player) {
        final Part part = PART.get(player);
        return part == null ? NONE : part;
    }

    private static void put(Player player, Part part) {
        if (part.equals(NONE)) {
            PART.detach(player);
        } else {
            PART.attach(player, part);
        }
    }
}
