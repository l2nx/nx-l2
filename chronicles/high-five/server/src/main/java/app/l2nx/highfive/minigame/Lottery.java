/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.minigame.model.LotteryNumbers;
import it.unimi.dsi.fastutil.ints.IntSortedSet;
import it.unimi.dsi.fastutil.ints.IntSortedSets;

/** The lottery ticket a player fills in before buying it. */
public final class Lottery {
    public static final int NUMBERS_ON_TICKET = 5;

    private Lottery() {}

    public static void takeBlankTicket(Player player) {
        LotteryNumbers.KEY.detach(player);
    }

    /** Marks the number, or clears its mark. A full ticket takes no further number. */
    public static void toggle(Player player, int number) {
        LotteryNumbers numbers = LotteryNumbers.KEY.get(player);
        if (numbers == null) {
            numbers = new LotteryNumbers();
            LotteryNumbers.KEY.attach(player, numbers);
        }
        final IntSortedSet marked = numbers.getMarked();
        if (!marked.remove(number) && (marked.size() < NUMBERS_ON_TICKET)) {
            marked.add(number);
        }
    }

    public static IntSortedSet markedBy(Player player) {
        final LotteryNumbers numbers = LotteryNumbers.KEY.get(player);
        return numbers == null ? IntSortedSets.EMPTY_SET : IntSortedSets.unmodifiable(numbers.getMarked());
    }
}
