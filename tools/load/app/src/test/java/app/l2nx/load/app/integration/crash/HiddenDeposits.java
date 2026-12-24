/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.AskedDeposit;
import app.l2nx.load.app.integration.crash.model.PaidLines;
import app.l2nx.load.app.integration.crash.model.PaidLines.Growth;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Explains the fees of warehouses by what the bots have put in. A growth of a shelf is one deposit, or several of one pile that
 * add up to it exactly; a deposit that is shown explains nothing else. A fee without a growth needs a deposit of the same bot
 * that somebody took from at once.
 */
final class HiddenDeposits {
    private final List<Span> deposits = new ArrayList<>();

    private record Span(AskedDeposit deposit, Instant saved) {
        boolean isIn(PaidLines commit) {
            return !commit.at().isBefore(deposit.at())
                    && !commit.at().isAfter(saved)
                    && commit.payers().contains(deposit.by());
        }

        boolean isOf(Growth growth) {
            return deposit.templateId() == growth.templateId()
                    && deposit.shelf().equals(growth.shelf());
        }
    }

    /** @param within the longest until a save has what was asked for */
    void add(List<AskedDeposit> asked, Duration within) {
        asked.forEach(deposit -> deposits.add(new Span(deposit, deposit.at().plus(within))));
    }

    /**
     * @param commits in their order, also those whose fees need no explanation
     * @return the commits with a fee that is left, one for each
     */
    List<Instant> unexplained(List<PaidLines> commits) {
        final List<Span> free = new ArrayList<>(deposits);
        final List<Instant> unexplained = new ArrayList<>();
        for (PaidLines commit : commits) {
            int left = commit.feesWithoutAGrowth();
            for (Growth growth : commit.growths()) {
                final List<Span> shown = shownBy(
                        growth,
                        free.stream()
                                .filter(span -> span.isIn(commit) && span.isOf(growth))
                                .toList());
                free.removeAll(shown);
                left -= Math.max(0, shown.size() - 1);
            }
            for (Span hidden : free.stream()
                    .filter(span -> span.isIn(commit) && span.deposit().takenFrom())
                    .limit(Math.max(0, left))
                    .toList()) {
                free.remove(hidden);
                left--;
            }
            unexplained.addAll(Collections.nCopies(Math.max(0, left), commit.at()));
        }
        return unexplained;
    }

    /** The first deposits in a row that add up to the growth, none when no row does. */
    private static List<Span> shownBy(Growth growth, List<Span> candidates) {
        for (int first = 0; first < candidates.size(); first++) {
            long pieces = 0;
            for (int last = first; last < candidates.size(); last++) {
                pieces += candidates.get(last).deposit().pieces();
                if (pieces == growth.pieces()) {
                    return List.copyOf(candidates.subList(first, last + 1));
                }
            }
        }
        return List.of();
    }
}
