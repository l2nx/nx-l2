/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/**
 * No id on purpose: an item that came back under another one is the same to its holder.
 *
 * @param augmentation {@code null} for an item without one
 * @param elements values by element code
 * @param pet it is the control item of a pet stored in {@code game.pets}
 */
@Builder(toBuilder = true)
public record StoredItem(
        int templateId, long count, int enchantLevel, String augmentation, Map<String, String> elements, boolean pet) {
    public StoredItem {
        elements = Map.copyOf(elements);
    }
}
