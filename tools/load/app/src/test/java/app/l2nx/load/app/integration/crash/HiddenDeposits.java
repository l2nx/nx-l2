/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Lines the bots put into a warehouse that no save may show: each explains one fee, taken in a commit soon after it. */
final class HiddenDeposits {
    private final List<Span> deposits = new ArrayList<>();

    private record Span(Instant asked, Instant saved) {
        boolean contains(Instant commit) {
            return !commit.isBefore(asked) && !commit.isAfter(saved);
        }
    }

    /** @param within the longest until a save has what was asked for */
    void add(List<Instant> asked, Duration within) {
        asked.forEach(at -> deposits.add(new Span(at, at.plus(within))));
    }

    int count() {
        return deposits.size();
    }

    /**
     * @param fees the commits that took one, in their order
     * @return those left without a deposit
     */
    List<Instant> unexplained(List<Instant> fees) {
        final List<Span> free = new ArrayList<>(deposits);
        final List<Instant> unexplained = new ArrayList<>();
        for (Instant fee : fees) {
            // The one that ends first: the others may still explain a later fee.
            final Optional<Span> deposit =
                    free.stream().filter(span -> span.contains(fee)).min(Comparator.comparing(Span::saved));
            deposit.ifPresentOrElse(free::remove, () -> unexplained.add(fee));
        }
        return unexplained;
    }
}
