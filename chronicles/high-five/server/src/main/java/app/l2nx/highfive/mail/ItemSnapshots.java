/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemViews;

public final class ItemSnapshots {
    private ItemSnapshots() {}

    public static AttachmentSnapshot of(Item item, int slot, long count) {
        return AttachmentSnapshot.builder()
                .slot(slot)
                .itemTemplateId(item.getId())
                .count(count)
                .enchantLevel(item.getEnchantLevel())
                .customType1(item.getCustomType1())
                .customType2(item.getCustomType2())
                .manaLeft(ItemViews.manaLeft(item))
                .itemExpiresAt(ItemViews.expiresAt(item))
                .augmentation(ItemViews.augmentation(item))
                .elements(ItemViews.elements(item))
                .enchantOptions(ItemViews.enchantOptions(item.getId(), item.getEnchantLevel()))
                .build();
    }
}
