/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import lombok.Builder;

/**
 * What one commit shows of warehouses.
 *
 * @param payers whose adena has changed
 * @param growths of the shelves
 * @param feesWithoutAGrowth how many more fees were taken than there are growths
 */
@Builder(toBuilder = true)
public record PaidLines(Instant at, Set<String> payers, List<Growth> growths, int feesWithoutAGrowth) {
    public PaidLines {
        payers = Set.copyOf(payers);
        growths = List.copyOf(growths);
    }

    public record Growth(int templateId, Holder shelf, long pieces) {}
}
