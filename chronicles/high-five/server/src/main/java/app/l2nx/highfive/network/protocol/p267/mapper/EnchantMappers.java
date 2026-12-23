/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.enchant.view.AttributeEnchanted;
import app.l2nx.highfive.enchant.view.AttributeRemoved;
import app.l2nx.highfive.enchant.view.AttributeWindowShown;
import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantItemPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportPlaced;
import app.l2nx.highfive.enchant.view.RemovableAttributesShown;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.enchant.view.ScrollWindowShown;
import app.l2nx.highfive.enchant.view.SkillEnchantPriceShown;
import app.l2nx.highfive.enchant.view.SkillEnchantRoutesShown;
import app.l2nx.highfive.enchant.view.SkillEnchanted;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ChooseInventoryItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.EnchantResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAttributeEnchantResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBaseAttributeCancelResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExChooseInventoryAttributeItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExEnchantSkillInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExEnchantSkillInfoDetail;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExEnchantSkillResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutEnchantSupportItemResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPutEnchantTargetItemResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowBaseAttributeCancelWindow;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class EnchantMappers implements P267Table {
    private static final int SUCCEEDED = 0;
    private static final int DESTROYED = 1;
    private static final int CANCELLED = 2;
    private static final int RESET = 3;
    private static final int DESTROYED_FOR_NOTHING = 4;
    private static final int RETAINED = 5;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ScrollWindowShown.class, event -> new ChooseInventoryItem(event.scrollTemplateId())),
                shared(EnchantItemPlaced.class, event -> new ExPutEnchantTargetItemResult(event.itemHandle())),
                shared(EnchantSupportPlaced.class, event -> new ExPutEnchantSupportItemResult(event.itemHandle())),
                shared(AttributeWindowShown.class, ExChooseInventoryAttributeItem::new),
                shared(AttributeEnchanted.class, event -> new ExAttributeEnchantResult(event.step())),
                shared(RemovableAttributesShown.class, event -> new ExShowBaseAttributeCancelWindow(event.rows())),
                shared(
                        AttributeRemoved.class,
                        event -> new ExBaseAttributeCancelResult(event.itemHandle(), event.attribute())),
                shared(SkillEnchanted.class, event -> new ExEnchantSkillResult(event.succeeded())),
                shared(SkillEnchantRoutesShown.class, ExEnchantSkillInfo::new),
                shared(SkillEnchantPriceShown.class, ExEnchantSkillInfoDetail::new),
                shared(ScrollEnchantCancelled.class, _ -> new EnchantResult(CANCELLED, 0, 0)),
                shared(
                        EnchantEnded.class,
                        event -> new EnchantResult(resultOf(event), event.crystalTemplateId(), event.crystals())));
    }

    private static int resultOf(EnchantEnded event) {
        return switch (event.end()) {
            case SUCCEEDED -> SUCCEEDED;
            case DESTROYED -> event.crystals() > 0 ? DESTROYED : DESTROYED_FOR_NOTHING;
            case RESET -> RESET;
            case RETAINED -> RETAINED;
        };
    }
}
