/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.autoshot.view.AutoShotsSwitched;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.inventory.view.GroupReuseShown;
import app.l2nx.highfive.inventory.view.LinkedItemShown;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.item.view.ChristmasSealShown;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryInspected;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.InventoryTotals;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.pet.view.PetBagChanged;
import app.l2nx.highfive.pet.view.PetBagShown;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SExUserInfoInvenweight;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate.ChangeType;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import app.l2nx.protocol.game.p557.wire.AutoShotKind;
import app.l2nx.protocol.game.p557.wire.SExAdenaInvenCount;
import app.l2nx.protocol.game.p557.wire.SExAutoSoulshot;
import app.l2nx.protocol.game.p557.wire.SExQuestItemList;
import app.l2nx.protocol.game.p557.wire.SExRpItemLink;
import app.l2nx.protocol.game.p557.wire.SExStorageMaxCount;
import app.l2nx.protocol.game.p557.wire.SExUseSharedGroupItem;
import app.l2nx.protocol.game.p557.wire.SGmViewItemlist;
import app.l2nx.protocol.game.p557.wire.SPetInventoryUpdate;
import app.l2nx.protocol.game.p557.wire.SPetItemList;
import app.l2nx.protocol.game.p557.wire.SShowXmasSeal;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class InventoryMappers implements P557Table {
    private final ItemData templates;
    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(InventoryInspected.class, this::inspected).sizeHint(4_096),
                shared(ChristmasSealShown.class, event -> new SShowXmasSeal(event.itemTemplateId())),
                shared(InventoryChanged.class, this::changed),
                shared(InventoryShown.class, this::shown),
                shared(
                        PetBagShown.class,
                        event -> new SPetItemList(
                                event.items().stream().map(items::item).toList())),
                shared(
                        PetBagChanged.class,
                        event -> new SPetInventoryUpdate(
                                event.changes().stream().map(this::change).toList())),
                shared(LinkedItemShown.class, event -> new SExRpItemLink(items.item(event.item()))),
                shared(StorageLimitsShown.class, InventoryMappers::limits),
                shared(AutoShotsSwitched.class, this::autoShots),
                shared(
                        GroupReuseShown.class,
                        event -> SExUseSharedGroupItem.builder()
                                .itemId(event.itemTemplateId())
                                .reuseGroup(event.reuseGroup())
                                .leftSeconds((int) event.left().toSeconds())
                                .totalSeconds((int) event.total().toSeconds())
                                .build()));
    }

    private List<SGmViewItemlist> inspected(InventoryInspected event) {
        final List<Item> held = event.items().stream().map(items::item).toList();
        return List.of(
                new SGmViewItemlist.Header(event.ownerName(), event.limit(), held.size()),
                new SGmViewItemlist.Page(new SItemlist.Page(held.size(), held)));
    }

    private SExAutoSoulshot autoShots(AutoShotsSwitched event) {
        return SExAutoSoulshot.builder()
                .itemId(event.itemTemplateId())
                .active(event.active())
                .kind(
                        switch (templates.getTemplate(event.itemTemplateId()).getDefaultAction()) {
                            case SPIRITSHOT -> AutoShotKind.SPIRITSHOT;
                            case SUMMON_SOULSHOT -> AutoShotKind.SUMMON_SOULSHOT;
                            case SUMMON_SPIRITSHOT -> AutoShotKind.SUMMON_SPIRITSHOT;
                            default -> AutoShotKind.SOULSHOT;
                        })
                .build();
    }

    private List<Object> changed(InventoryChanged event) {
        final List<Object> packets = new ArrayList<>(4);
        final List<SInventoryUpdate.Change> takenOff = event.changes().stream()
                .filter(change ->
                        (change.kind() == Kind.REMOVED) && change.item().worn())
                .map(change -> new SInventoryUpdate.Change(ChangeType.MODIFIED, items.item(takenOff(change.item()))))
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
            case ADDED -> new SInventoryUpdate.Change(ChangeType.ADDED, items.item(change.item()));
            case MODIFIED -> new SInventoryUpdate.Change(ChangeType.MODIFIED, items.item(change.item()));
            case REMOVED -> new SInventoryUpdate.Change(ChangeType.REMOVED, items.item(takenOff(change.item())));
        };
    }

    // Quest items are not told to be blocked: the client's layout for that is not known, and the game refuses their
    // use.
    private List<Object> shown(InventoryShown event) {
        final List<Item> ordinary = new ArrayList<>(event.items().size());
        final List<Item> quest = new ArrayList<>();
        for (ItemView item : event.items()) {
            (template(item).isQuestItem() ? quest : ordinary).add(items.item(item));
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

    private static SExStorageMaxCount limits(StorageLimitsShown event) {
        return SExStorageMaxCount.builder()
                .bag(event.bag())
                .warehouse(event.warehouse())
                .clanWarehouse(event.clanWarehouse())
                .sellStore(event.sellStore())
                .buyStore(event.buyStore())
                .dwarvenRecipes(event.dwarvenRecipes())
                .commonRecipes(event.commonRecipes())
                .bagFromSkills(event.bagFromSkills())
                .questItems(event.questItems())
                .build();
    }

    private ItemTemplate template(ItemView item) {
        return templates.getTemplate(item.itemTemplateId());
    }
}
