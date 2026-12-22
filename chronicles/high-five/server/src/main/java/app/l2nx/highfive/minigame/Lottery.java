/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import it.unimi.dsi.fastutil.ints.IntRBTreeSet;
import it.unimi.dsi.fastutil.ints.IntSortedSet;
import it.unimi.dsi.fastutil.ints.IntSortedSets;
import lombok.Getter;

/** The lottery ticket a player fills in before buying it. */
public final class Lottery {
    private static final ComponentKey<LotteryNumbers> LOTTERY_NUMBERS = ComponentKey.of(LotteryNumbers.class);

    public static final int NUMBERS_ON_TICKET = 5;

    private Lottery() {}

    public static void takeBlankTicket(Player player) {
        LOTTERY_NUMBERS.detach(player);
    }

    /** Marks the number, or clears its mark. A full ticket takes no further number. */
    public static void toggle(Player player, int number) {
        LotteryNumbers numbers = LOTTERY_NUMBERS.get(player);
        if (numbers == null) {
            numbers = new LotteryNumbers();
            LOTTERY_NUMBERS.attach(player, numbers);
        }
        final IntSortedSet marked = numbers.getMarked();
        if (!marked.remove(number) && (marked.size() < NUMBERS_ON_TICKET)) {
            marked.add(number);
        }
    }

    public static IntSortedSet markedBy(Player player) {
        final LotteryNumbers numbers = LOTTERY_NUMBERS.get(player);
        return numbers == null ? IntSortedSets.EMPTY_SET : IntSortedSets.unmodifiable(numbers.getMarked());
    }

    /** The numbers a player marked on a lottery ticket that is not bought yet. */
    @Getter
    private static final class LotteryNumbers {
        private final IntSortedSet marked = new IntRBTreeSet();
    }
}
