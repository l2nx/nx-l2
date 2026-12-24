/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.freight.view.FreightReceiversShown;
import app.l2nx.highfive.freight.view.SendableFreightShown;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewWarehouseWithdrawList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PackageSendableList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PackageToList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.WareHouseDepositList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.WareHouseWithdrawalList;
import app.l2nx.highfive.warehouse.view.DepositShown;
import app.l2nx.highfive.warehouse.view.WarehouseInspected;
import app.l2nx.highfive.warehouse.view.WithdrawalShown;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class WarehouseMappers implements P267Table {
    private static final int IN_A_LIST = 0;

    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        WarehouseInspected.class,
                        event -> new GMViewWarehouseWithdrawList(
                                event.ownerName(), event.adena(), infos(event.items()))),
                shared(DepositShown.class, this::deposit),
                shared(WithdrawalShown.class, this::withdrawal),
                shared(FreightReceiversShown.class, PackageToList::new),
                shared(
                        SendableFreightShown.class,
                        event -> new PackageSendableList(event.receiverHandle(), event.adena(), infos(event.items()))));
    }

    private WareHouseDepositList deposit(DepositShown event) {
        return new WareHouseDepositList(
                WareHouseWithdrawalList.typeOf(event.kind()), event.adena(), infos(event.items()));
    }

    private WareHouseWithdrawalList withdrawal(WithdrawalShown event) {
        return new WareHouseWithdrawalList(
                WareHouseWithdrawalList.typeOf(event.kind()), event.adena(), infos(event.items()));
    }

    private List<ItemInfo> infos(List<ItemView> views) {
        return views.stream()
                .map(item -> new ItemInfo(item, items.getTemplate(item.itemTemplateId()), IN_A_LIST))
                .toList();
    }
}
