/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/**
 * Dimensional items of a character.
 *
 * @param waiting by the number of the line: how many pieces the merchant still has for it
 * @param pieces in the bag
 */
@Builder(toBuilder = true)
public record HeldGifts(Map<Integer, Long> waiting, long pieces) {
    public HeldGifts {
        waiting = Map.copyOf(waiting);
    }
}
