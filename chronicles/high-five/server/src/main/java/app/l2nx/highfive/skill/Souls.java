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
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** The souls a Kamael gathers for its skills. */
public final class Souls {
    private static final ComponentKey<HeldCount> KEY = ComponentKey.of(HeldCount.class);
    private static final ComponentKey<Spent> SPENT = ComponentKey.of(Spent.class);
    private static final double POWER_OF_EACH = 0.048;

    private Souls() {}

    /** The hit follows the payment, for a crowd in several passes. */
    private record Spent(int skillId, int count) {}

    public static int of(Player player) {
        return HeldCounts.of(player, KEY);
    }

    /** Whoever calls it keeps to the most the player may hold. */
    public static void add(Player player, int count) {
        final int souls = of(player) + count;
        set(player, souls);
        player.tell(MessageShown.builder(MessageKey.YOUR_SOUL_COUNT_HAS_INCREASED_BY_S1_IT_IS_NOW_AT_S2)
                .number(count)
                .number(souls)
                .build());
        player.showStatusIcons();
    }

    /** As many as the skill takes at most, or all there are. */
    public static void spend(Player player, Skill skill) {
        final int spent = Math.min(of(player), skill.getMaxSoulConsumeCount());
        SPENT.attach(player, new Spent(skill.getId(), spent));
        set(player, of(player) - spent);
        player.showStatusIcons();
    }

    /** What the damage of the skill is multiplied by for the souls its cast has taken. */
    public static double powerOf(Creature caster, Skill skill) {
        final Spent spent = SPENT.get(caster);
        return (spent == null) || (spent.skillId != skill.getId()) ? 1 : 1 + (spent.count * POWER_OF_EACH);
    }

    public static void clear(Player player) {
        drop(player);
        player.showStatusIcons();
    }

    /** The client is not told. */
    public static void drop(Player player) {
        HeldCounts.drop(player, KEY);
    }

    private static void set(Player player, int count) {
        HeldCounts.set(player, KEY, count, () -> clear(player));
    }
}
