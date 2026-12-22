/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.exchange.view.ExchangeConfirmed;
import app.l2nx.highfive.exchange.view.ExchangeOpened;
import app.l2nx.highfive.exchange.view.ItemOffered;
import app.l2nx.highfive.exchange.view.PartnerConfirmed;
import app.l2nx.highfive.exchange.view.PartnerOfferedItem;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.wire.STradeAdd;
import app.l2nx.protocol.game.p557.wire.STradeDone;
import app.l2nx.protocol.game.p557.wire.STradePressOk;
import app.l2nx.protocol.game.p557.wire.STradeRequest;
import app.l2nx.protocol.game.p557.wire.STradeStart;
import app.l2nx.protocol.game.p557.wire.STradeUpdate;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ExchangeMappers implements P557Table {
    private static final int LIST_SIZE_HINT = 4_096;

    private final P557Items items;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ExchangeAsked.class, event -> new STradeRequest(event.handle(), event.level())),
                shared(ExchangeOpened.class, this::opened).sizeHint(LIST_SIZE_HINT),
                shared(ItemOffered.class, this::offered),
                shared(PartnerOfferedItem.class, event -> added(STradeAdd.Half.PARTNER, event.item())),
                shared(ExchangeConfirmed.class, _ -> new STradePressOk(STradeAdd.Half.OWN)),
                shared(PartnerConfirmed.class, _ -> new STradePressOk(STradeAdd.Half.PARTNER)),
                shared(ExchangeClosed.class, event -> new STradeDone(event.done())));
    }

    private List<STradeStart> opened(ExchangeOpened event) {
        final ExchangeOpened.Partner partner = event.partner();
        return List.of(
                STradeStart.Header.builder()
                        .objectId(partner.handle())
                        .level(partner.level())
                        .friend(partner.friend())
                        .clanMate(partner.clanMate())
                        .ally(partner.ally())
                        .build(),
                new STradeStart.Page(event.items().stream().map(items::item).toList()));
    }

    /** The window shows the item among the offers and what is left of it in the list of the player's items. */
    private List<Object> offered(ItemOffered event) {
        final List<Object> packets = new ArrayList<>(added(STradeAdd.Half.OWN, event.item()));
        packets.add(new STradeUpdate.Header());
        packets.add(new STradeUpdate.Page(
                items.item(event.item().toBuilder().count(event.left()).build()), event.left() == 0));
        return packets;
    }

    private List<STradeAdd> added(STradeAdd.Half half, ItemView offered) {
        final Item item = items.item(offered);
        return List.of(
                new STradeAdd(half, STradeAdd.Part.HEADER, item), new STradeAdd(half, STradeAdd.Part.PAGE, item));
    }
}
