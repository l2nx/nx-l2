/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.item.Elements;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.InventoryTotals;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SExUserInfoInvenweight;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate.ChangeType;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import app.l2nx.protocol.game.p557.wire.SExAdenaInvenCount;
import app.l2nx.protocol.game.p557.wire.SExQuestItemList;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class InventoryMappers implements P557Table {
    private static final int NO_WINDOW_SLOT = 0xFF;
    private static final int NO_MANA = -1;
    private static final int NO_TIME_LIMIT = -9_999;
    private static final int NO_ATTACK_ELEMENT = -2;

    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(InventoryChanged.class, this::changed), shared(InventoryShown.class, this::shown));
    }

    private List<Object> changed(InventoryChanged event) {
        final List<Object> packets = new ArrayList<>(4);
        final List<SInventoryUpdate.Change> takenOff = event.changes().stream()
                .filter(change ->
                        (change.kind() == Kind.REMOVED) && change.item().worn())
                .map(change -> new SInventoryUpdate.Change(ChangeType.MODIFIED, item(takenOff(change.item()))))
                .toList();
        if (!takenOff.isEmpty()) {
            packets.add(update(takenOff));
        }
        packets.add(update(event.changes().stream().map(this::change).toList()));
        packets.addAll(totals(event.player(), event.totals()));
        return packets;
    }

    private static SInventoryUpdate update(List<SInventoryUpdate.Change> changes) {
        return new SInventoryUpdate(0, changes.size(), changes);
    }

    private static ItemView takenOff(ItemView item) {
        return item.toBuilder().worn(false).slot(0).build();
    }

    private SInventoryUpdate.Change change(Change change) {
        return switch (change.kind()) {
            case ADDED -> new SInventoryUpdate.Change(ChangeType.ADDED, item(change.item()));
            case MODIFIED -> new SInventoryUpdate.Change(ChangeType.MODIFIED, item(change.item()));
            case REMOVED -> new SInventoryUpdate.Change(ChangeType.REMOVED, item(takenOff(change.item())));
        };
    }

    // Quest items are not told to be blocked: the client's layout for that is not known, and the game refuses their
    // use.
    private List<Object> shown(InventoryShown event) {
        final List<Item> ordinary = new ArrayList<>(event.items().size());
        final List<Item> quest = new ArrayList<>();
        for (ItemView item : event.items()) {
            (template(item).isQuestItem() ? quest : ordinary).add(item(item));
        }
        final List<Object> packets = new ArrayList<>(6);
        packets.add(header(event, ordinary.size()));
        packets.add(new SItemlist.Page(ordinary.size(), ordinary));
        packets.add(new SExQuestItemList.Header(quest.size()));
        packets.add(new SExQuestItemList.Page(new SItemlist.Page(quest.size(), quest)));
        packets.addAll(totals(event.player(), event.totals()));
        return packets;
    }

    private static SItemlist.Header header(InventoryShown event, int total) {
        final InventoryShown.Block block = event.block();
        return (block == null)
                ? new SItemlist.Header(event.opens(), null, List.of(), total)
                : new SItemlist.Header(event.opens(), block.allows() ? 1 : 0, block.itemTemplateIds(), total);
    }

    private static List<Object> totals(int player, InventoryTotals totals) {
        return List.of(
                SExAdenaInvenCount.builder()
                        .adena(totals.adena())
                        .usedSlots(totals.usedSlots())
                        .build(),
                SExUserInfoInvenweight.builder()
                        .objectId(player)
                        .currentWeight(totals.load())
                        .maxWeight(totals.maxLoad())
                        .build());
    }

    private ItemTemplate template(ItemView item) {
        return items.getTemplate(item.itemTemplateId());
    }

    private Item item(ItemView item) {
        final ItemTemplate template = template(item);
        return Item.builder()
                .objectId(item.handle())
                .itemId(template.getDisplayId())
                .slot((item.worn() || template.isQuestItem()) ? NO_WINDOW_SLOT : item.slot())
                .count(item.count())
                .type2(template.getType2())
                .customType1(item.customType1())
                .equipped(item.worn() ? 1 : 0)
                .bodyPart(template.getBodyPart().getMask())
                .enchantLevel(item.enchantLevel())
                // Of unknown meaning; 1 in nearly all recorded items.
                .reserved(1)
                .mana((item.manaLeft() == null) ? NO_MANA : item.manaLeft())
                .timeSec(secondsLeft(item.expiresAt()))
                .available(true)
                .augmentation(augmentation(item.augmentation()))
                .attribute(attribute(item.elements()))
                .build();
    }

    private static int secondsLeft(Instant expiresAt) {
        return (expiresAt == null)
                ? NO_TIME_LIMIT
                : (int) ((expiresAt.toEpochMilli() - ClockBridge.wallMillis()) / 1_000);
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
