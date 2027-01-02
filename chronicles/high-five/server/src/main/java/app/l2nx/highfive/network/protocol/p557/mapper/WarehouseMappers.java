/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.freight.view.FreightReceiversShown;
import app.l2nx.highfive.freight.view.SendableFreightShown;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.view.DepositShown;
import app.l2nx.highfive.warehouse.view.WarehouseInspected;
import app.l2nx.highfive.warehouse.view.WithdrawalShown;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.wire.SGmViewWarehouseWithdrawList;
import app.l2nx.protocol.game.p557.wire.SPackageSendableList;
import app.l2nx.protocol.game.p557.wire.SPackageToList;
import app.l2nx.protocol.game.p557.wire.SWarehouseDepositList;
import app.l2nx.protocol.game.p557.wire.SWarehouseWithdrawList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A freight has the number of the player's own warehouse, as for the High Five client. */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class WarehouseMappers implements P557Table {
    private static final int LIST_SIZE_HINT = 4_096;

    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(WarehouseInspected.class, this::inspected).sizeHint(LIST_SIZE_HINT),
                shared(DepositShown.class, this::deposit).sizeHint(LIST_SIZE_HINT),
                shared(WithdrawalShown.class, this::withdrawal).sizeHint(LIST_SIZE_HINT),
                shared(FreightReceiversShown.class, WarehouseMappers::receivers),
                shared(SendableFreightShown.class, this::sendable).sizeHint(LIST_SIZE_HINT));
    }

    private List<SGmViewWarehouseWithdrawList> inspected(WarehouseInspected event) {
        return List.of(
                new SGmViewWarehouseWithdrawList.Header(
                        event.ownerName(), event.adena(), event.items().size()),
                new SGmViewWarehouseWithdrawList.Page(items(event.items())));
    }

    private List<SWarehouseDepositList> deposit(DepositShown event) {
        final int warehouse =
                (event.kind() == WarehouseKind.CLAN) ? SWarehouseDepositList.CLAN : SWarehouseDepositList.OWN;
        return List.of(
                SWarehouseDepositList.Header.builder()
                        .warehouse(warehouse)
                        .adena(event.adena())
                        .total(event.items().size())
                        .build(),
                new SWarehouseDepositList.Page(warehouse, items(event.items())));
    }

    private List<SWarehouseWithdrawList> withdrawal(WithdrawalShown event) {
        return List.of(
                SWarehouseWithdrawList.Header.builder()
                        .warehouse(
                                (event.kind() == WarehouseKind.CLAN)
                                        ? SWarehouseWithdrawList.CLAN
                                        : SWarehouseWithdrawList.OWN)
                        .adena(event.adena())
                        .usedSlots(event.usedSlots())
                        .total(event.items().size())
                        .build(),
                new SWarehouseWithdrawList.Page(event.usedSlots(), items(event.items())));
    }

    private static SPackageToList receivers(FreightReceiversShown event) {
        return new SPackageToList(event.receivers().stream()
                .map(receiver -> new SPackageToList.Receiver(receiver.handle(), receiver.name()))
                .toList());
    }

    private List<SPackageSendableList> sendable(SendableFreightShown event) {
        return List.of(
                SPackageSendableList.Header.builder()
                        .receiverId(event.receiverHandle())
                        .adena(event.adena())
                        .total(event.items().size())
                        .build(),
                new SPackageSendableList.Page(items(event.items())));
    }

    private List<Item> items(List<ItemView> views) {
        return views.stream().map(items::item).toList();
    }
}
