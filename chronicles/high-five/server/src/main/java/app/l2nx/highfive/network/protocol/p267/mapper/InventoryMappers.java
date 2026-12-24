/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.inventory.view.AutoShotsSwitched;
import app.l2nx.highfive.inventory.view.GroupReuseShown;
import app.l2nx.highfive.inventory.view.LinkedItemShown;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.item.view.ChristmasSealShown;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryInspected;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAutoSoulShot;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExRpItemLink;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExStorageMaxCount;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExUseSharedGroupItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryContent;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetInventoryUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowXMasSeal;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.pet.view.PetBagChanged;
import app.l2nx.highfive.pet.view.PetBagShown;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class InventoryMappers implements P267Table {
    private static final int IN_A_LIST = 0;

    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        InventoryInspected.class,
                        event -> new GMViewItemList(
                                event.ownerName(),
                                event.limit(),
                                event.items().stream()
                                        .map(item -> info(item, IN_A_LIST))
                                        .toList())),
                shared(ChristmasSealShown.class, event -> new ShowXMasSeal(event.itemTemplateId())),
                shared(InventoryChanged.class, this::changed),
                shared(InventoryShown.class, this::shown),
                shared(
                        PetBagShown.class,
                        event -> new PetItemList(event.items().stream()
                                .map(item -> info(item, IN_A_LIST))
                                .toList())),
                shared(
                        PetBagChanged.class,
                        event -> new PetInventoryUpdate(
                                event.changes().stream().map(this::info).toList())),
                shared(LinkedItemShown.class, event -> new ExRpItemLink(info(event.item(), IN_A_LIST))),
                shared(StorageLimitsShown.class, ExStorageMaxCount::new),
                shared(
                        AutoShotsSwitched.class,
                        event -> new ExAutoSoulShot(event.itemTemplateId(), event.active() ? 1 : 0)),
                shared(
                        GroupReuseShown.class,
                        event -> new ExUseSharedGroupItem(
                                event.itemTemplateId(),
                                event.reuseGroup(),
                                event.left().toMillis(),
                                (int) event.total().toMillis())));
    }

    private List<ServerPacket> changed(InventoryChanged event) {
        final List<ServerPacket> packets = new ArrayList<>(3);
        final List<ItemInfo> takenOff = new ArrayList<>(0);
        final List<ItemInfo> items = new ArrayList<>(event.changes().size());
        for (Change change : event.changes()) {
            if ((change.kind() == Kind.REMOVED) && change.item().worn()) {
                takenOff.add(info(takenOff(change.item()), code(Kind.MODIFIED)));
            }
            items.add(info(change));
        }
        if (!takenOff.isEmpty()) {
            packets.add(new InventoryUpdate(takenOff));
        }
        packets.add(new InventoryUpdate(items));
        final StatusUpdate load = new StatusUpdate(event.player());
        load.addAttribute(StatusUpdate.CUR_LOAD, event.totals().load());
        packets.add(load);
        return packets;
    }

    private static ItemView takenOff(ItemView item) {
        return item.toBuilder().worn(false).slot(0).build();
    }

    private List<ServerPacket> shown(InventoryShown event) {
        final List<ItemInfo> ordinary = new ArrayList<>(event.items().size());
        final List<ItemInfo> quest = new ArrayList<>();
        for (ItemView item : event.items()) {
            final ItemInfo info = info(item, IN_A_LIST);
            (info.getItem().isQuestItem() ? quest : ordinary).add(info);
        }
        return List.of(
                InventoryContent.items(ordinary, event.opens(), event.block()),
                InventoryContent.questItems(quest, event.block()));
    }

    private ItemInfo info(Change change) {
        final boolean gone = change.kind() == Kind.REMOVED;
        return info(gone ? takenOff(change.item()) : change.item(), code(change.kind()));
    }

    private ItemInfo info(ItemView item, int change) {
        return new ItemInfo(item, items.getTemplate(item.itemTemplateId()), change);
    }

    private static int code(Kind kind) {
        return switch (kind) {
            case ADDED -> 1;
            case MODIFIED -> 2;
            case REMOVED -> 3;
        };
    }
}
