/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** The souls a Kamael gathers for its skills. */
public final class Souls {
    private static final ComponentKey<HeldCount> KEY = ComponentKey.of(HeldCount.class);

    private Souls() {}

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

    /** All of them of a player who has fewer: a skill takes at most so many. */
    public static void spend(Player player, int most) {
        set(player, of(player) - most);
        player.showStatusIcons();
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
