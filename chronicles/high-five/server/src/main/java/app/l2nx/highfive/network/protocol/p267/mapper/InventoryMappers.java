/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryContent;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class InventoryMappers implements P267Table {
    private static final int IN_A_LIST = 0;
    private static final int LIST_BYTES = 4_096;

    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                perViewer(InventoryChanged.class, this::changed),
                shared(InventoryShown.class, this::shown).sizeHint(LIST_BYTES));
    }

    private List<ServerPacket> changed(InventoryChanged event, GameClient viewer) {
        final List<ServerPacket> packets = new ArrayList<>(3);
        final List<ItemInfo> takenOff = event.changes().stream()
                .filter(change ->
                        (change.kind() == Kind.REMOVED) && change.item().worn())
                .map(change -> change.item().toBuilder().worn(false).slot(0).build())
                .map(item -> info(item, code(Kind.MODIFIED)))
                .toList();
        if (!takenOff.isEmpty()) {
            packets.add(new InventoryUpdate(takenOff));
        }
        if (!event.changes().isEmpty()) {
            packets.add(
                    new InventoryUpdate(event.changes().stream().map(this::info).toList()));
        }
        final StatusUpdate load = new StatusUpdate(viewer.getPlayer());
        load.addAttribute(StatusUpdate.CUR_LOAD, event.load());
        packets.add(load);
        return packets;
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
        return info(change.item(), code(change.kind()));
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
