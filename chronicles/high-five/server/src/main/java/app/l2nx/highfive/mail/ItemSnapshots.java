/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;

public final class ItemSnapshots {
    private ItemSnapshots() {}

    public static AttachmentSnapshot of(Item item, int slot, long count) {
        final ItemView view = ItemViews.of(item);
        return AttachmentSnapshot.builder()
                .slot(slot)
                .itemTemplateId(view.itemTemplateId())
                .count(count)
                .enchantLevel(view.enchantLevel())
                .customType1(view.customType1())
                .customType2(view.customType2())
                .manaLeft(view.manaLeft())
                .itemExpiresAt(view.expiresAt())
                .augmentation(view.augmentation())
                .elements(view.elements())
                .enchantOptions(view.enchantOptions())
                .build();
    }
}
