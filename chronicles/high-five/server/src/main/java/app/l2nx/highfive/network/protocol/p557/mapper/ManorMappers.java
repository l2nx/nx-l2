/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.manor.view.CropBuyersShown;
import app.l2nx.highfive.manor.view.CropPlanShown;
import app.l2nx.highfive.manor.view.CropPlanShown.Purchase;
import app.l2nx.highfive.manor.view.CropProcurementShown;
import app.l2nx.highfive.manor.view.CropsToSellShown;
import app.l2nx.highfive.manor.view.CropsToSellShown.Demand;
import app.l2nx.highfive.manor.view.ManorBasicsShown;
import app.l2nx.highfive.manor.view.SeedPlanShown;
import app.l2nx.highfive.manor.view.SeedPlanShown.Sale;
import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.manor.view.SeedTraits;
import app.l2nx.highfive.manor.view.SeedsForSaleShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.protocol.game.p557.wire.SBuyListSeed;
import app.l2nx.protocol.game.p557.wire.SExShowCropInfo;
import app.l2nx.protocol.game.p557.wire.SExShowCropSetting;
import app.l2nx.protocol.game.p557.wire.SExShowManorDefaultInfo;
import app.l2nx.protocol.game.p557.wire.SExShowProcureCropDetail;
import app.l2nx.protocol.game.p557.wire.SExShowSeedInfo;
import app.l2nx.protocol.game.p557.wire.SExShowSeedSetting;
import app.l2nx.protocol.game.p557.wire.SExShowSellCropList;
import java.util.List;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Fields as in {@code p267}; no real client confirms these packets. */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ManorMappers implements P557Table {
    private static final Sale NO_SALE = new Sale(0, 0);
    private static final Purchase NO_PURCHASE = new Purchase(0, 0, 0);
    private static final Demand NO_DEMAND = new Demand(0, 0, 0);
    private static final int NO_CASTLE = -1;

    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(SeedsForSaleShown.class, this::seedsForSale),
                shared(CropsToSellShown.class, ManorMappers::cropsToSell),
                shared(SeedProductionShown.class, ManorMappers::seeds),
                shared(CropProcurementShown.class, ManorMappers::crops),
                shared(ManorBasicsShown.class, ManorMappers::basics),
                shared(SeedPlanShown.class, ManorMappers::seedPlan),
                shared(CropPlanShown.class, ManorMappers::cropPlan),
                shared(CropBuyersShown.class, ManorMappers::buyers));
    }

    private SBuyListSeed seedsForSale(SeedsForSaleShown event) {
        return new SBuyListSeed(
                event.adena(),
                event.castleId(),
                event.offers().stream()
                        .map(offer -> new SBuyListSeed.Product(
                                items.item(ShopMappers.view(
                                        new ShopOffersShown.Offer(offer.seedId(), offer.count(), offer.price()))),
                                offer.price()))
                        .toList());
    }

    private static app.l2nx.protocol.game.p557.wire.SeedTraits traits(SeedTraits traits) {
        return new app.l2nx.protocol.game.p557.wire.SeedTraits(traits.level(), traits.reward1(), traits.reward2());
    }

    private static SExShowSellCropList cropsToSell(CropsToSellShown event) {
        return new SExShowSellCropList(
                event.castleId(),
                event.rows().stream()
                        .map(row -> {
                            final Demand demand =
                                    Optional.ofNullable(row.demand()).orElse(NO_DEMAND);
                            return SExShowSellCropList.Row.builder()
                                    .objectId(row.itemHandle())
                                    .cropId(row.cropId())
                                    .traits(traits(row.traits()))
                                    .castleId(row.demand() == null ? NO_CASTLE : event.castleId())
                                    .left(demand.left())
                                    .price(demand.price())
                                    .reward(demand.reward())
                                    .held(row.held())
                                    .build();
                        })
                        .toList());
    }

    private static SExShowSeedInfo seeds(SeedProductionShown event) {
        return new SExShowSeedInfo(
                event.readOnly(),
                event.castleId(),
                event.rows().stream()
                        .map(row -> SExShowSeedInfo.Row.builder()
                                .seedId(row.seedId())
                                .left(row.left())
                                .planned(row.planned())
                                .price(row.price())
                                .traits(traits(row.traits()))
                                .build())
                        .toList());
    }

    private static SExShowCropInfo crops(CropProcurementShown event) {
        return new SExShowCropInfo(
                event.readOnly(),
                event.castleId(),
                event.rows().stream()
                        .map(row -> SExShowCropInfo.Row.builder()
                                .cropId(row.cropId())
                                .left(row.left())
                                .planned(row.planned())
                                .price(row.price())
                                .reward(row.reward())
                                .traits(traits(row.traits()))
                                .build())
                        .toList());
    }

    private static SExShowManorDefaultInfo basics(ManorBasicsShown event) {
        return new SExShowManorDefaultInfo(
                event.readOnly(),
                event.rows().stream()
                        .map(row -> SExShowManorDefaultInfo.Row.builder()
                                .cropId(row.cropId())
                                .seedPrice(row.seedPrice())
                                .cropPrice(row.cropPrice())
                                .traits(traits(row.traits()))
                                .build())
                        .toList());
    }

    private static SExShowSeedSetting seedPlan(SeedPlanShown event) {
        return new SExShowSeedSetting(
                event.castleId(),
                event.rows().stream()
                        .map(row -> {
                            final Sale current =
                                    Optional.ofNullable(row.current()).orElse(NO_SALE);
                            final Sale next = Optional.ofNullable(row.next()).orElse(NO_SALE);
                            return SExShowSeedSetting.Row.builder()
                                    .seedId(row.seedId())
                                    .traits(traits(row.traits()))
                                    .limit(row.limit())
                                    .cost(row.cost())
                                    .minPrice(row.minPrice())
                                    .maxPrice(row.maxPrice())
                                    .currentCount(current.count())
                                    .currentPrice(current.price())
                                    .nextCount(next.count())
                                    .nextPrice(next.price())
                                    .build();
                        })
                        .toList());
    }

    private static SExShowCropSetting cropPlan(CropPlanShown event) {
        return new SExShowCropSetting(
                event.castleId(),
                event.rows().stream()
                        .map(row -> {
                            final Purchase current =
                                    Optional.ofNullable(row.current()).orElse(NO_PURCHASE);
                            final Purchase next =
                                    Optional.ofNullable(row.next()).orElse(NO_PURCHASE);
                            return SExShowCropSetting.Row.builder()
                                    .cropId(row.cropId())
                                    .traits(traits(row.traits()))
                                    .limit(row.limit())
                                    .minPrice(row.minPrice())
                                    .maxPrice(row.maxPrice())
                                    .currentCount(current.count())
                                    .currentPrice(current.price())
                                    .currentReward(current.reward())
                                    .nextCount(next.count())
                                    .nextPrice(next.price())
                                    .nextReward(next.reward())
                                    .build();
                        })
                        .toList());
    }

    private static SExShowProcureCropDetail buyers(CropBuyersShown event) {
        return new SExShowProcureCropDetail(
                event.cropId(),
                event.rows().stream()
                        .map(row -> SExShowProcureCropDetail.Row.builder()
                                .castleId(row.castleId())
                                .left(row.left())
                                .price(row.price())
                                .reward(row.reward())
                                .build())
                        .toList());
    }
}
