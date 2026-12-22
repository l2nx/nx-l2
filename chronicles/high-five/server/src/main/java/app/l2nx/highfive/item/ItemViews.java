/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.item.Elements;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.mechanics.options.EnchantOptions;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/** What an item shows of itself, in the types every client and the mail understand. */
public final class ItemViews {
    private static final int AUGMENTATION_OPTION_BITS = 16;
    private static final int AUGMENTATION_OPTION_MASK = 0xFFFF;
    private static final byte NO_ATTACK_ELEMENT = -2;

    private ItemViews() {}

    public static ItemView of(Item item) {
        return ItemView.builder()
                .handle(item.getObjectId())
                .itemTemplateId(item.getId())
                .slot(item.getLocationSlot())
                .worn(item.isEquipped())
                .count(item.getCount())
                .enchantLevel(item.getEnchantLevel())
                .customType1(item.getCustomType1())
                .customType2(item.getCustomType2())
                .manaLeft(manaLeft(item))
                .expiresAt(expiresAt(item))
                .augmentation(augmentation(item))
                .elements(elements(item))
                .enchantOptions(enchantOptions(item.getId(), item.getEnchantLevel()))
                .build();
    }

    /** @return {@code null} for an item without mana */
    public static Integer manaLeft(Item item) {
        final int mana = item.getMana();
        return mana < 0 ? null : mana;
    }

    /** @return {@code null} for an item without a time limit */
    public static Instant expiresAt(Item item) {
        return item.isTimeLimitedItem() ? Instant.ofEpochMilli(item.getTime()) : null;
    }

    public static List<Integer> enchantOptions(int itemTemplateId, int enchantLevel) {
        final EnchantOptions options = EnchantItemOptionsData.getInstance().getOptions(itemTemplateId, enchantLevel);
        if (options == null) {
            return List.of();
        }
        return Arrays.stream(options.getOptions()).boxed().toList();
    }

    /**
     * High Five packs both options into one id, the first in the low half.
     *
     * @return {@code null} for an item without one
     */
    public static Augmentation augmentation(Item item) {
        if (!item.isAugmented()) {
            return null;
        }
        final int id = item.getAugmentation().getAugmentationId();
        return new Augmentation(id & AUGMENTATION_OPTION_MASK, id >>> AUGMENTATION_OPTION_BITS);
    }

    /** @return the id High Five shows, 0 for an item without an augmentation */
    public static int augmentationId(Augmentation augmentation) {
        return augmentation == null
                ? 0
                : (augmentation.option2() << AUGMENTATION_OPTION_BITS)
                        | (augmentation.option1() & AUGMENTATION_OPTION_MASK);
    }

    /** @return {@code null} for an item without attributes */
    public static Elements elements(Item item) {
        final byte attackElement = item.getAttackElementType();
        final Elements elements = Elements.builder()
                .attackElement(attackElement == NO_ATTACK_ELEMENT ? null : (int) attackElement)
                .attackElementPower(item.getAttackElementPower())
                .fire(item.getElementDefAttr(Elementals.FIRE))
                .water(item.getElementDefAttr(Elementals.WATER))
                .wind(item.getElementDefAttr(Elementals.WIND))
                .earth(item.getElementDefAttr(Elementals.EARTH))
                .holy(item.getElementDefAttr(Elementals.HOLY))
                .dark(item.getElementDefAttr(Elementals.DARK))
                .build();
        return elements.equals(Elements.builder().build()) ? null : elements;
    }
}
