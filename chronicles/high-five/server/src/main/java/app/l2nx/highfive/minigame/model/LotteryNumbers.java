/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.model;

import app.l2nx.highfive.entity.ComponentKey;
import it.unimi.dsi.fastutil.ints.IntRBTreeSet;
import it.unimi.dsi.fastutil.ints.IntSortedSet;
import lombok.Getter;

/** The numbers a player marked on a lottery ticket that is not bought yet. */
@Getter
public final class LotteryNumbers {
    public static final ComponentKey<LotteryNumbers> KEY = ComponentKey.of(LotteryNumbers.class);

    private final IntSortedSet marked = new IntRBTreeSet();
}
