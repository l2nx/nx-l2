/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.friend.view.FriendAdded;
import app.l2nx.highfive.friend.view.FriendInvited;
import app.l2nx.highfive.friend.view.FriendPresenceChanged;
import app.l2nx.highfive.friend.view.FriendRemoved;
import app.l2nx.highfive.friend.view.FriendSaid;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.friend.view.FriendsShown;
import app.l2nx.highfive.mail.view.MailFriendsShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SFriendAddRequest;
import app.l2nx.protocol.game.p557.wire.SFriendList;
import app.l2nx.protocol.game.p557.wire.SFriendRemove;
import app.l2nx.protocol.game.p557.wire.SFriendStatus;
import app.l2nx.protocol.game.p557.wire.SL2FriendAdd;
import app.l2nx.protocol.game.p557.wire.SL2FriendList;
import app.l2nx.protocol.game.p557.wire.SL2FriendSay;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class FriendMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(MailFriendsShown.class, event -> new SFriendList(rows(event.friends())))
                        .sizeHint(1_024),
                shared(FriendInvited.class, event -> new SFriendAddRequest(event.inviterName())),
                shared(FriendsShown.class, event -> new SL2FriendList(rows(event.friends())))
                        .sizeHint(1_024),
                shared(FriendAdded.class, event -> added(event.friend())),
                shared(
                        FriendRemoved.class,
                        event -> new SFriendRemove(event.friend().name())),
                shared(FriendPresenceChanged.class, event -> presence(event.friend())),
                shared(
                        FriendSaid.class,
                        event -> new SL2FriendSay(event.receiverName(), event.senderName(), event.text())));
    }

    private static List<SL2FriendList.Friend> rows(List<FriendView> friends) {
        return friends.stream()
                .map(friend -> SL2FriendList.Friend.builder()
                        .objectId(friend.handle())
                        .name(friend.name())
                        .online(friend.online())
                        .level(friend.level())
                        .classId(friend.classId())
                        .build())
                .toList();
    }

    private static SL2FriendAdd added(FriendView friend) {
        return new SL2FriendAdd(friend.handle(), friend.name(), friend.online());
    }

    private static SFriendStatus presence(FriendView friend) {
        return new SFriendStatus(friend.online(), friend.name(), friend.handle());
    }
}
