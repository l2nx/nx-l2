/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import java.util.List;
import lombok.Builder;

/**
 * What a merchant lets the player try on.
 *
 * @param price of every single one
 */
@Builder(toBuilder = true)
public record TryOnOffersShown(int listId, long adena, long price, List<Integer> itemTemplateIds) implements ViewEvent {
    public TryOnOffersShown {
        itemTemplateIds = List.copyOf(itemTemplateIds);
    }

    /** @param grade the best the player may wear */
    public static TryOnOffersShown of(BuyListHolder list, int grade, long adena) {
        return builder()
                .listId(list.getListId())
                .adena(adena)
                .price(GeneralConfig.WEAR_PRICE)
                .itemTemplateIds(list.getProducts().stream()
                        .map(Product::getItem)
                        .filter(item ->
                                item.isEquipable() && (item.getCrystalType().getLevel() <= grade))
                        .map(ItemTemplate::getId)
                        .toList())
                .build();
    }
}
