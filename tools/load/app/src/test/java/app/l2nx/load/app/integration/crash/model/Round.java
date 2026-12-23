/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/**
 * @param goodsOnlySold adena changes hands only to pay, and the goods of stores only for their price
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
        boolean tradersRestored) {}
