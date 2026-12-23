/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.view.CraftShown;
import app.l2nx.highfive.recipe.view.RecipeBookShown;
import app.l2nx.highfive.recipe.view.WorkshopCraftShown;
import app.l2nx.highfive.recipe.view.WorkshopEditorShown;
import app.l2nx.highfive.recipe.view.WorkshopShown;
import app.l2nx.protocol.game.p557.wire.SRecipeBookItemList;
import app.l2nx.protocol.game.p557.wire.SRecipeItemMakeInfo;
import app.l2nx.protocol.game.p557.wire.SRecipeShopItemInfo;
import app.l2nx.protocol.game.p557.wire.SRecipeShopManageList;
import app.l2nx.protocol.game.p557.wire.SRecipeShopManageList.Offer;
import app.l2nx.protocol.game.p557.wire.SRecipeShopSellList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class RecipeMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        RecipeBookShown.class,
                        event -> new SRecipeBookItemList(kind(event.dwarven()), event.maxMp(), event.recipeIds())),
                shared(
                        CraftShown.class,
                        event -> SRecipeItemMakeInfo.builder()
                                .recipeId(event.recipeId())
                                .kind(kind(event.dwarven()))
                                .mp(event.mp())
                                .maxMp(event.maxMp())
                                .succeeded(event.succeeded())
                                .build()),
                shared(
                        WorkshopEditorShown.class,
                        event -> SRecipeShopManageList.builder()
                                .ownerId(event.ownerHandle())
                                .kind(kind(event.dwarven()))
                                .adena((int) Math.min(event.adena(), Integer.MAX_VALUE))
                                .recipeIds(event.recipeIds())
                                .offers(offers(event.offers()))
                                .build()),
                shared(
                        WorkshopShown.class,
                        event -> SRecipeShopSellList.builder()
                                .masterId(event.masterHandle())
                                .mp(event.mp())
                                .maxMp(event.maxMp())
                                .adena(event.adena())
                                .offers(offers(event.offers()))
                                .build()),
                shared(
                        WorkshopCraftShown.class,
                        event -> SRecipeShopItemInfo.builder()
                                .masterId(event.masterHandle())
                                .recipeId(event.offer().recipeId())
                                .mp(event.mp())
                                .maxMp(event.maxMp())
                                .price(event.offer().price())
                                .build()));
    }

    private static int kind(boolean dwarven) {
        return dwarven ? SRecipeBookItemList.DWARVEN : SRecipeBookItemList.COMMON;
    }

    private static List<Offer> offers(List<WorkshopOffer> offers) {
        return offers.stream()
                .map(offer -> new Offer(offer.recipeId(), offer.price()))
                .toList();
    }
}
