/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/**
 * @param goodsOnlySold adena changes hands only to pay, and the goods of stores only for their price
 * @param visitors whether characters of their own play beside the bots, each at one thing, and the bots have a list of duties
 * @param comeBacks whether bots leave one after another right after an item has moved, or invited to a party, and come back
 * @param smith whether {@code SmithClient} plays beside the bots, with whatever else the round has
 * @param linkedOneByOne a linked save takes one member in a pass and the game goes on in between, as with a group of thousands
 * @param tradersRestored the server of the round puts traders back, whom an earlier one was killed with
 */
@Builder(toBuilder = true)
public record Round(
        String name,
        boolean groundSaved,
        boolean lateCommits,
        boolean goodsOnlySold,
        boolean petsDie,
        boolean refusedValue,
        boolean visitors,
        boolean comeBacks,
        boolean smith,
        boolean linkedOneByOne,
        boolean tradersRestored) {}
