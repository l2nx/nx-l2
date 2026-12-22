/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.item.view.ItemView;
import lombok.Builder;

/**
 * One kind of thing a multisell takes or gives.
 *
 * @param itemTemplateId 0 for points
 * @param points {@code null} for an item
 * @param kept only asked for, not taken
 * @param like the item of the player it shows: of a price, that very item goes; {@code null} for any of the kind
 */
@Builder(toBuilder = true)
public record MultisellGood(
        int itemTemplateId, Points points, long count, int enchantLevel, boolean kept, ItemView like) {}
