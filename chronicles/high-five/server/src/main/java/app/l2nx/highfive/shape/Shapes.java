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
package app.l2nx.highfive.shape;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import org.jspecify.annotations.Nullable;

/** What a player is turned into: another shape, or a stance, which keeps their own. Nobody else is ever in one. */
public final class Shapes {
    private static final ComponentKey<Shape> SHAPE = ComponentKey.of(Shape.class);

    private Shapes() {}

    private record Shape(Transform transform) {}

    /** The state alone: whoever turns a player goes by {@code Transformations}. */
    public static void set(Player player, Transform transform) {
        SHAPE.attach(player, new Shape(transform));
    }

    public static void clear(Player player) {
        SHAPE.detach(player);
    }

    /** @return a stance as well, {@code null} for who is in neither */
    public static @Nullable Transform of(Creature creature) {
        final Shape shape = SHAPE.get(creature);
        return shape == null ? null : shape.transform();
    }

    /** In another shape. A stance is none. */
    public static boolean isTransformed(Creature creature) {
        final Transform transform = of(creature);
        return (transform != null) && !transform.isStance();
    }

    public static boolean isInStance(Creature creature) {
        final Transform transform = of(creature);
        return (transform != null) && transform.isStance();
    }

    /** @return 0 for who is in no other shape */
    public static int idOf(Player player) {
        return isTransformed(player) ? of(player).getId() : 0;
    }

    /** @return 0 for who is in no other shape */
    public static int displayIdOf(Player player) {
        return isTransformed(player) ? of(player).getDisplayId() : 0;
    }
}
