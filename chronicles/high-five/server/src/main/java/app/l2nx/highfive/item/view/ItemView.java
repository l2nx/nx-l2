/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.item.Elements;
import java.time.Instant;
import java.util.List;
import lombok.Builder;

/**
 * One item as its owner sees it.
 *
 * @param slot of the paperdoll while it is worn, else of the inventory
 * @param customType1 its meaning depends on the item: the round of a lottery ticket, the lane of a race ticket, else 0
 * @param customType2 as the first: a part of the numbers of a lottery ticket, the bet of a race ticket in hundreds of
 *     adena, 1 on the collar of a pet with a name, else 0
 * @param manaLeft {@code null} for an item without mana
 * @param expiresAt {@code null} for an item without a time limit
 * @param augmentation {@code null} for an item without one
 * @param elements {@code null} for an item without attributes
 * @param enchantOptions at most three, in their order on the item
 */
@Builder(toBuilder = true)
public record ItemView(
        int handle,
        int itemTemplateId,
        int slot,
        boolean worn,
        long count,
        int enchantLevel,
        int customType1,
        int customType2,
        Integer manaLeft,
        Instant expiresAt,
        Augmentation augmentation,
        Elements elements,
        List<Integer> enchantOptions) {
    public ItemView {
        enchantOptions = List.copyOf(enchantOptions);
    }
}
