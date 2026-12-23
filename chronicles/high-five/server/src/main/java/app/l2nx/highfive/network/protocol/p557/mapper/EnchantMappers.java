/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.enchant.view.AttributeEnchanted;
import app.l2nx.highfive.enchant.view.AttributeRemoved;
import app.l2nx.highfive.enchant.view.AttributeWindowShown;
import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantItemPlaced;
import app.l2nx.highfive.enchant.view.EnchantScrollPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportTakenOut;
import app.l2nx.highfive.enchant.view.RemovableAttributesShown;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.enchant.view.ScrollWindowShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SChooseInventoryItem;
import app.l2nx.protocol.game.p557.serverpackets.SEnchantResult;
import app.l2nx.protocol.game.p557.serverpackets.SExAttributeEnchantResult;
import app.l2nx.protocol.game.p557.serverpackets.SExChooseInventoryAttributeItem;
import app.l2nx.protocol.game.p557.serverpackets.SExPutEnchantSupportItemResult;
import app.l2nx.protocol.game.p557.serverpackets.SExPutEnchantTargetItemResult;
import app.l2nx.protocol.game.p557.wire.SExBaseAttributeCancelResult;
import app.l2nx.protocol.game.p557.wire.SExPutEnchantScrollItemResult;
import app.l2nx.protocol.game.p557.wire.SExRemoveEnchantSupportItemResult;
import app.l2nx.protocol.game.p557.wire.SExShowBaseAttributeCancelWindow;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class EnchantMappers implements P557Table {
    /** TODO: seen by no client yet, taken from High Five. */
    private static final int RESET = 3;

    private static final int SOME_SUCCEEDED = 0;
    private static final int NONE_SUCCEEDED = 2;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ScrollWindowShown.class, event -> new SChooseInventoryItem(event.scrollTemplateId())),
                shared(EnchantScrollPlaced.class, event -> new SExPutEnchantScrollItemResult(event.scrollHandle())),
                shared(EnchantSupportTakenOut.class, _ -> SExRemoveEnchantSupportItemResult.INSTANCE),
                shared(EnchantItemPlaced.class, event -> new SExPutEnchantTargetItemResult(event.itemHandle())),
                shared(EnchantSupportPlaced.class, event -> new SExPutEnchantSupportItemResult(event.itemHandle())),
                shared(
                        AttributeWindowShown.class,
                        event -> SExChooseInventoryAttributeItem.builder()
                                .stoneTemplateId(event.stoneTemplateId())
                                .stoneCount(event.stones())
                                .attribute(event.attribute())
                                .level(event.level())
                                .itemObjectIds(event.itemHandles())
                                .build()),
                shared(
                        AttributeEnchanted.class,
                        event -> SExAttributeEnchantResult.builder()
                                .result(event.succeeded() > 0 ? SOME_SUCCEEDED : NONE_SUCCEEDED)
                                .weapon(event.weapon())
                                .attribute(event.attribute())
                                .previousPower(event.powerBefore())
                                .power(event.power())
                                .successCount(event.succeeded())
                                .failCount(event.failed())
                                .build()),
                shared(
                        RemovableAttributesShown.class,
                        event -> new SExShowBaseAttributeCancelWindow(event.rows().stream()
                                .map(row -> new SExShowBaseAttributeCancelWindow.Row(row.itemHandle(), row.price()))
                                .toList())),
                shared(
                        AttributeRemoved.class,
                        event -> new SExBaseAttributeCancelResult(event.itemHandle(), event.attribute())),
                shared(
                        ScrollEnchantCancelled.class,
                        _ -> SEnchantResult.builder()
                                .result(SEnchantResult.CANCELLED)
                                .build()),
                shared(
                        EnchantEnded.class,
                        event -> SEnchantResult.builder()
                                .result(resultOf(event))
                                .crystalItemTemplateId(event.crystalTemplateId())
                                .crystalCount(event.crystals())
                                .level(event.level())
                                .build()));
    }

    private static int resultOf(EnchantEnded event) {
        return switch (event.end()) {
            case SUCCEEDED -> SEnchantResult.SUCCESS;
            case DESTROYED ->
                event.crystals() > 0 ? SEnchantResult.DESTROYED : SEnchantResult.DESTROYED_WITHOUT_CRYSTALS;
            case RESET -> RESET;
            case RETAINED -> SEnchantResult.FAILED_ITEM_KEPT;
        };
    }
}
