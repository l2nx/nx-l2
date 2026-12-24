/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/**
 * What a clan leader and the clan have.
 *
 * @param airship whether the clan may summon one
 * @param items in the bag of the leader, by template
 */
@Builder(toBuilder = true)
public record HeldClan(int level, boolean airship, long reputation, long sp, long fame, Map<Integer, Long> items) {
    public HeldClan {
        items = Map.copyOf(items);
    }

    public long held(int template) {
        return items.getOrDefault(template, 0L);
    }
}
