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
package app.l2nx.highfive.movement;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;

/** The last place a player has come to by a free way: they are led back there when a door or a fence was passed since. */
public final class LastPlace {
    private static final ComponentKey<Kept> KEPT = ComponentKey.of(Kept.class);

    private LastPlace() {}

    private record Kept(GeoPoint place) {}

    public static void keep(Player player, GeoPoint place) {
        KEPT.attach(player, new Kept(place));
    }

    public static void keepPresent(Player player) {
        keep(player, new GeoPoint(player.getX(), player.getY(), player.getZ()));
    }

    /** Every player in the world has one, from being loaded on. */
    public static GeoPoint of(Player player) {
        return KEPT.require(player).place();
    }

    public static void leadBack(Player player) {
        final GeoPoint place = of(player);
        player.stopMove(new Location(place.x(), place.y(), place.z()));
    }
}
