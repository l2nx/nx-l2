/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.augmentation.view.AugmentationRemoved;
import app.l2nx.highfive.augmentation.view.AugmentationRolled;
import app.l2nx.highfive.augmentation.view.AugmentationWindowShown;
import app.l2nx.highfive.augmentation.view.AugmentedItemPlaced;
import app.l2nx.highfive.augmentation.view.GemstonesPlaced;
import app.l2nx.highfive.augmentation.view.LifeStonePlaced;
import app.l2nx.highfive.augmentation.view.RemovalPriceShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutCommissionResultForVariationMake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutIntensiveResultForVariationMake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutItemResultForVariationCancel;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutItemResultForVariationMake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowVariationCancelWindow;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowVariationMakeWindow;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVariationCancelResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVariationResult;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class AugmentationMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        AugmentationWindowShown.class,
                        event -> event.removal()
                                ? ExShowVariationCancelWindow.STATIC_PACKET
                                : ExShowVariationMakeWindow.STATIC_PACKET),
                shared(
                        AugmentedItemPlaced.class,
                        event -> new ExPutItemResultForVariationMake(event.itemHandle(), event.itemTemplateId())),
                shared(
                        LifeStonePlaced.class,
                        event -> new ExPutIntensiveResultForVariationMake(
                                event.stoneHandle(),
                                event.stoneTemplateId(),
                                event.gemstoneTemplateId(),
                                event.gemstones())),
                shared(
                        GemstonesPlaced.class,
                        event -> new ExPutCommissionResultForVariationMake(
                                event.gemstoneHandle(), event.count(), event.gemstoneTemplateId())),
                shared(
                        AugmentationRolled.class,
                        event -> new ExVariationResult(event.option1(), event.option2(), event.succeeded() ? 1 : 0)),
                shared(RemovalPriceShown.class, ExPutItemResultForVariationCancel::new),
                shared(AugmentationRemoved.class, event -> new ExVariationCancelResult(event.succeeded() ? 1 : 0)));
    }
}
