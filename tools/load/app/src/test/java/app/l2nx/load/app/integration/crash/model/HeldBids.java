/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/** What a bidder has: the adena in the bag, and its bids by the auctioneer who keeps them. */
@Builder(toBuilder = true)
public record HeldBids(long adena, Map<Integer, Long> bids) {
    public HeldBids {
        bids = Map.copyOf(bids);
    }
}
