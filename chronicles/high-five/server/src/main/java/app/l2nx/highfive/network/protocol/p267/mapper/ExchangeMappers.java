/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.exchange.view.ExchangeConfirmed;
import app.l2nx.highfive.exchange.view.ExchangeOpened;
import app.l2nx.highfive.exchange.view.ItemOffered;
import app.l2nx.highfive.exchange.view.PartnerConfirmed;
import app.l2nx.highfive.exchange.view.PartnerOfferedItem;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SendTradeRequest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeDone;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeOtherAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeOtherDone;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeOwnAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeStart;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeUpdate;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ExchangeMappers implements P267Table {
    private static final int IN_A_LIST = 0;

    private final ItemData items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ExchangeAsked.class, event -> new SendTradeRequest(event.handle())),
                shared(ExchangeOpened.class, this::opened),
                shared(ItemOffered.class, this::offered),
                shared(PartnerOfferedItem.class, event -> new TradeOtherAdd(info(event.item()))),
                // This client knows by itself that its player has confirmed.
                shared(ExchangeConfirmed.class, _ -> List.of()),
                shared(PartnerConfirmed.class, _ -> TradeOtherDone.STATIC_PACKET),
                shared(ExchangeClosed.class, event -> new TradeDone(event.done() ? 1 : 0)));
    }

    private TradeStart opened(ExchangeOpened event) {
        return new TradeStart(
                event.partner().handle(), event.items().stream().map(this::info).toList());
    }

    /** The window shows the item among the offers and takes it out of the list of what is left. */
    private List<ServerPacket> offered(ItemOffered event) {
        final ItemInfo item = info(event.item());
        return List.of(new TradeOwnAdd(item), new TradeUpdate(item, event.left()));
    }

    private ItemInfo info(ItemView item) {
        return new ItemInfo(item, items.getTemplate(item.itemTemplateId()), IN_A_LIST);
    }
}
