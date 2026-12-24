/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.augmentation.view.AugmentationApplied;
import app.l2nx.highfive.augmentation.view.AugmentationRemoved;
import app.l2nx.highfive.augmentation.view.AugmentationRolled;
import app.l2nx.highfive.augmentation.view.AugmentationWindowShown;
import app.l2nx.highfive.augmentation.view.AugmentedItemPlaced;
import app.l2nx.highfive.augmentation.view.GemstonesPlaced;
import app.l2nx.highfive.augmentation.view.LifeStonePlaced;
import app.l2nx.highfive.augmentation.view.RemovalPriceShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SExApplyVariationOption;
import app.l2nx.protocol.game.p557.serverpackets.SExVariationResult;
import app.l2nx.protocol.game.p557.wire.SExPutVariationCancelResult;
import app.l2nx.protocol.game.p557.wire.SExPutVariationFeeResult;
import app.l2nx.protocol.game.p557.wire.SExPutVariationItemResult;
import app.l2nx.protocol.game.p557.wire.SExPutVariationStoneResult;
import app.l2nx.protocol.game.p557.wire.SExShowVariationWindow;
import app.l2nx.protocol.game.p557.wire.SExVariationCancelResult;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class AugmentationMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(AugmentationWindowShown.class, event -> new SExShowVariationWindow(event.removal())),
                shared(
                        AugmentedItemPlaced.class,
                        event -> new SExPutVariationItemResult(event.itemHandle(), event.itemTemplateId())),
                shared(
                        LifeStonePlaced.class,
                        event -> SExPutVariationStoneResult.builder()
                                .stoneObjectId(event.stoneHandle())
                                .stoneTemplateId(event.stoneTemplateId())
                                .feeTemplateId(event.gemstoneTemplateId())
                                .feeCount(event.gemstones())
                                .build()),
                shared(
                        GemstonesPlaced.class,
                        event -> new SExPutVariationFeeResult(
                                event.gemstoneHandle(), event.gemstoneTemplateId(), event.count())),
                shared(
                        AugmentationRolled.class,
                        event -> SExVariationResult.builder()
                                .option1(event.option1())
                                .option2(event.option2())
                                .success(event.succeeded())
                                .build()),
                shared(
                        AugmentationApplied.class,
                        event -> SExApplyVariationOption.builder()
                                .success(event.applied())
                                .objectId(event.itemHandle())
                                .option1(event.option1())
                                .option2(event.option2())
                                .build()),
                shared(
                        RemovalPriceShown.class,
                        event -> SExPutVariationCancelResult.builder()
                                .objectId(event.itemHandle())
                                .itemTemplateId(event.itemTemplateId())
                                .option1(event.option1())
                                .option2(event.option2())
                                .adena(event.adena())
                                .build()),
                shared(AugmentationRemoved.class, event -> new SExVariationCancelResult(event.succeeded())));
    }
}
