/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.character.view.PcCafePointsShown;
import app.l2nx.highfive.character.view.TitleColorsOffered;
import app.l2nx.highfive.item.view.PremiumItemsShown;
import app.l2nx.highfive.item.view.PremiumItemsWaiting;
import app.l2nx.highfive.mail.view.MailContactAdded;
import app.l2nx.highfive.mail.view.MailContactsShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SExAddPostFriend;
import app.l2nx.protocol.game.p557.wire.SExChangeNicknameColor;
import app.l2nx.protocol.game.p557.wire.SExNotifyPremiumItem;
import app.l2nx.protocol.game.p557.wire.SExPccafePointInfo;
import app.l2nx.protocol.game.p557.wire.SExPremiumItemList;
import app.l2nx.protocol.game.p557.wire.SExShowPostFriend;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * The address book, the colour of a title and what the player has from outside of the game. Fields as in {@code p267};
 * no real client confirms these packets.
 */
@Component
final class AccountMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(MailContactsShown.class, event -> new SExShowPostFriend(event.names())),
                shared(MailContactAdded.class, event -> new SExAddPostFriend(event.name(), event.added())),
                shared(TitleColorsOffered.class, event -> new SExChangeNicknameColor(event.itemHandle())),
                shared(
                        PcCafePointsShown.class,
                        event -> new SExPccafePointInfo(event.points(), event.change(), event.time() * 3)),
                shared(PremiumItemsShown.class, AccountMappers::premiumItems),
                shared(PremiumItemsWaiting.class, _ -> new SExNotifyPremiumItem()));
    }

    private static SExPremiumItemList premiumItems(PremiumItemsShown event) {
        return new SExPremiumItemList(event.rows().stream()
                .map(row -> SExPremiumItemList.Row.builder()
                        .number(row.number())
                        .ownerId(event.ownerHandle())
                        .itemTemplateId(row.itemTemplateId())
                        .count(row.count())
                        .sender(row.sender())
                        .build())
                .toList());
    }
}
