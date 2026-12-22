/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.item.Elements;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** An item as every item list of this client carries it. */
@Slf4j
@Component
@RequiredArgsConstructor
final class P557Items {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();
    private static final int NO_WINDOW_SLOT = 0xFF;
    private static final int NO_MANA = -1;
    private static final int NO_TIME_LIMIT = -9_999;
    private static final int NO_ATTACK_ELEMENT = -2;

    private final ItemData templates;

    Item item(ItemView item) {
        final ItemTemplate template = templates.getTemplate(item.itemTemplateId());
        if (template == null) {
            if (RATE.tryAcquire("unknown-item")) {
                log.warn("No item template {}, shown as a bare item id", item.itemTemplateId());
            }
            return common(item)
                    .itemId(item.itemTemplateId())
                    .slot(item.slot())
                    .type2(ItemTemplate.TYPE2_OTHER)
                    .build();
        }
        return common(item)
                .itemId(template.getDisplayId())
                .slot((item.worn() || template.isQuestItem()) ? NO_WINDOW_SLOT : item.slot())
                .type2(template.getType2())
                .bodyPart(template.getBodyPart().getMask())
                .build();
    }

    private static Item.ItemBuilder common(ItemView item) {
        return Item.builder()
                .objectId(item.handle())
                .count(item.count())
                .customType1(item.customType1())
                .equipped(item.worn() ? 1 : 0)
                .enchantLevel(item.enchantLevel())
                // Of unknown meaning; 1 in nearly all recorded items.
                .reserved(1)
                .mana((item.manaLeft() == null) ? NO_MANA : item.manaLeft())
                .timeSec(secondsLeft(item.expiresAt()))
                .available(true)
                .augmentation(augmentation(item.augmentation()))
                .attribute(attribute(item.elements()));
    }

    private static int secondsLeft(Instant expiresAt) {
        return (expiresAt == null)
                ? NO_TIME_LIMIT
                : (int) Math.max(0, (expiresAt.toEpochMilli() - ClockBridge.wallMillis()) / 1_000);
    }

    private static Item.Augmentation augmentation(Augmentation augmentation) {
        return (augmentation == null) ? null : new Item.Augmentation(augmentation.option1(), augmentation.option2(), 0);
    }

    private static Item.Attribute attribute(Elements elements) {
        if (elements == null) {
            return null;
        }
        return Item.Attribute.builder()
                .attackType((elements.attackElement() == null) ? NO_ATTACK_ELEMENT : elements.attackElement())
                .attackPower(elements.attackElementPower())
                .defences(List.of(
                        elements.fire(),
                        elements.water(),
                        elements.wind(),
                        elements.earth(),
                        elements.holy(),
                        elements.dark()))
                .build();
    }
}
