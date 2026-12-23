/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantItemPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportPlaced;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.enchant.view.ScrollWindowShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SChooseInventoryItem;
import app.l2nx.protocol.game.p557.serverpackets.SEnchantResult;
import app.l2nx.protocol.game.p557.serverpackets.SExPutEnchantSupportItemResult;
import app.l2nx.protocol.game.p557.serverpackets.SExPutEnchantTargetItemResult;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class EnchantMappers implements P557Table {
    /** TODO: seen by no client yet, taken from High Five. */
    private static final int RESET = 3;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ScrollWindowShown.class, event -> new SChooseInventoryItem(event.scrollTemplateId())),
                shared(EnchantItemPlaced.class, event -> new SExPutEnchantTargetItemResult(event.itemHandle())),
                shared(EnchantSupportPlaced.class, event -> new SExPutEnchantSupportItemResult(event.itemHandle())),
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
