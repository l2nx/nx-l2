/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.shop.MultisellGood;
import app.l2nx.highfive.shop.MultisellOffer;
import app.l2nx.highfive.shop.view.MultisellShown;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.highfive.shop.view.TriedOnShown;
import app.l2nx.highfive.shop.view.TryOnOffersShown;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SExBuySellList;
import app.l2nx.protocol.game.p557.serverpackets.SMultiSellList;
import app.l2nx.protocol.game.p557.wire.SBuyPreviewInfo;
import app.l2nx.protocol.game.p557.wire.SBuyPreviewList;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
final class ShopMappers implements P557Table {
    private static final int LIST_SIZE_HINT = 4_096;
    private static final int PAGE_SIZE = 40;
    private static final int PREVIEW_SLOTS = 19;
    private static final int NO_TYPE = 65_535;
    private static final Item.Augmentation NO_AUGMENTATION = new Item.Augmentation(0, 0, 0);
    private static final Item.Attribute NO_ATTRIBUTE = new Item.Attribute(-2, 0, List.of(0, 0, 0, 0, 0, 0));
    private static final Item.Ensoul NO_SOUL_CRYSTALS = new Item.Ensoul(List.of(), List.of());

    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ShopOffersShown.class, this::offers).sizeHint(LIST_SIZE_HINT),
                shared(ShopSellListShown.class, this::sellList).sizeHint(LIST_SIZE_HINT),
                shared(TryOnOffersShown.class, this::tryOnOffers),
                shared(
                        TriedOnShown.class,
                        event -> new SBuyPreviewInfo(P557Paperdoll.SLOTS.stream()
                                .limit(PREVIEW_SLOTS)
                                .map(slot -> event.itemTemplateIds().getOrDefault(slot.worn(), 0))
                                .toList())),
                shared(MultisellShown.class, this::multisell).sizeHint(LIST_SIZE_HINT));
    }

    private SBuyPreviewList tryOnOffers(TryOnOffersShown event) {
        return SBuyPreviewList.builder()
                .adena(event.adena())
                .listId(event.listId())
                .rows(event.itemTemplateIds().stream()
                        .map(id -> items.item(view(new ShopOffersShown.Offer(id, 1, event.price()))))
                        .map(item -> SBuyPreviewList.Row.builder()
                                .itemId(item.itemId())
                                .type2(item.type2())
                                .bodyPart((int) item.bodyPart())
                                .price(event.price())
                                .build())
                        .toList())
                .build();
    }

    private SExBuySellList offers(ShopOffersShown event) {
        return SExBuySellList.Buy.builder()
                .adena(event.adena())
                .listId(event.listId())
                .usedSlots(event.usedSlots())
                .total(event.listed())
                .products(event.offers().stream()
                        .map(offer -> new SExBuySellList.Product(items.item(view(offer)), offer.price()))
                        .toList())
                .build();
    }

    // No item exists yet, so its template stands for the handle, as in High Five.
    private static ItemView view(ShopOffersShown.Offer offer) {
        return ItemView.builder()
                .handle(offer.itemTemplateId())
                .itemTemplateId(offer.itemTemplateId())
                .count(offer.count())
                .enchantOptions(List.of())
                .build();
    }

    private SExBuySellList sellList(ShopSellListShown event) {
        final List<ShopSellListShown.Row> refund = event.refund();
        return SExBuySellList.Sell.builder()
                .usedSlots(event.usedSlots())
                .items(event.items().stream()
                        .map(row -> new SExBuySellList.Product(items.item(row.item()), row.price()))
                        .toList())
                .refunds(IntStream.range(0, refund.size())
                        .mapToObj(position -> refund(refund.get(position), position))
                        .toList())
                .done(event.afterDeal())
                .build();
    }

    private SExBuySellList.Refund refund(ShopSellListShown.Row row, int position) {
        return new SExBuySellList.Refund(items.item(row.item()), position, row.price());
    }

    /** At least one page, or an empty list would open no window. */
    private List<SMultiSellList> multisell(MultisellShown event) {
        final List<MultisellOffer> offers = event.offers();
        final int pages = Math.max(1, Math.ceilDiv(offers.size(), PAGE_SIZE));
        return IntStream.range(0, pages)
                .mapToObj(page -> SMultiSellList.builder()
                        .listId(event.listId())
                        .page(1 + page)
                        .finished(page == (pages - 1))
                        .pageSize(PAGE_SIZE)
                        .entries(
                                offers
                                        .subList(page * PAGE_SIZE, Math.min(offers.size(), (page + 1) * PAGE_SIZE))
                                        .stream()
                                        .map(this::entry)
                                        .toList())
                        .build())
                .toList();
    }

    private SMultiSellList.Entry entry(MultisellOffer offer) {
        return SMultiSellList.Entry.builder()
                .entryId(offer.entryId())
                .stackable(offer.stackable())
                .details(details(null))
                .products(offer.products().stream().map(this::product).toList())
                .ingredients(offer.price().stream().map(this::ingredient).toList())
                .build();
    }

    private SMultiSellList.Product product(MultisellGood good) {
        final Item item = item(good);
        return SMultiSellList.Product.builder()
                .itemId(item == null ? good.points().getId() : item.itemId())
                .bodyPart(item == null ? 0 : item.bodyPart())
                .type2(item == null ? NO_TYPE : item.type2())
                .count(good.count())
                .enchantLevel(good.enchantLevel())
                .details(details(item))
                .build();
    }

    private SMultiSellList.Ingredient ingredient(MultisellGood good) {
        final Item item = item(good);
        return SMultiSellList.Ingredient.builder()
                .itemId(item == null ? good.points().getId() : item.itemId())
                .type2(item == null ? NO_TYPE : item.type2())
                .count(good.count())
                .enchantLevel(good.enchantLevel())
                .details(details(item))
                .build();
    }

    /** @return {@code null} for points */
    private Item item(MultisellGood good) {
        if (good.points() != null) {
            return null;
        }
        final ItemView like = good.like();
        return items.item(ItemView.builder()
                .itemTemplateId(good.itemTemplateId())
                .count(good.count())
                .enchantLevel(good.enchantLevel())
                .augmentation(like == null ? null : like.augmentation())
                .elements(like == null ? null : like.elements())
                .enchantOptions(List.of())
                .build());
    }

    private static SMultiSellList.Details details(Item item) {
        return new SMultiSellList.Details(
                (item == null) || (item.augmentation() == null) ? NO_AUGMENTATION : item.augmentation(),
                (item == null) || (item.attribute() == null) ? NO_ATTRIBUTE : item.attribute(),
                NO_SOUL_CRYSTALS);
    }
}
