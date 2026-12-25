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
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;

/** What the effects on a creature look like. The client takes them as the bits of three numbers. */
public final class VisualEffects {
    private static final ComponentKey<Seen> SEEN = ComponentKey.of(Seen.class);
    private static final Seen NONE = new Seen(0, 0, 0);

    private VisualEffects() {}

    private record Seen(int normal, int special, int event) {
        private Seen with(AbnormalVisualEffect effect) {
            final int mask = effect.getMask();
            if (effect.isEvent()) {
                return new Seen(normal, special, event | mask);
            }
            return effect.isSpecial()
                    ? new Seen(normal, special | mask, event)
                    : new Seen(normal | mask, special, event);
        }

        private Seen without(AbnormalVisualEffect effect) {
            final int mask = ~effect.getMask();
            if (effect.isEvent()) {
                return new Seen(normal, special, event & mask);
            }
            return effect.isSpecial()
                    ? new Seen(normal, special & mask, event)
                    : new Seen(normal & mask, special, event);
        }
    }

    private static Seen of(Creature creature) {
        final Seen seen = SEEN.get(creature);
        return seen == null ? NONE : seen;
    }

    public static int normalOf(Creature creature) {
        return of(creature).normal();
    }

    public static int specialOf(Creature creature) {
        return of(creature).special();
    }

    public static int eventOf(Creature creature) {
        return of(creature).event();
    }

    public static boolean has(Creature creature, AbnormalVisualEffect effect) {
        final Seen seen = of(creature);
        return seen.with(effect).equals(seen);
    }

    /** @param update whether to tell the viewers now */
    public static void start(Creature creature, boolean update, AbnormalVisualEffect... effects) {
        Seen seen = of(creature);
        for (AbnormalVisualEffect effect : effects) {
            seen = seen.with(effect);
        }
        keep(creature, seen, update);
    }

    /** @param update whether to tell the viewers now */
    public static void stop(Creature creature, boolean update, AbnormalVisualEffect... effects) {
        Seen seen = of(creature);
        for (AbnormalVisualEffect effect : effects) {
            seen = seen.without(effect);
        }
        keep(creature, seen, update);
    }

    private static void keep(Creature creature, Seen seen, boolean update) {
        if (seen.equals(NONE)) {
            SEEN.detach(creature);
        } else {
            SEEN.attach(creature, seen);
        }
        if (update) {
            creature.updateAbnormalEffect();
        }
    }
}
