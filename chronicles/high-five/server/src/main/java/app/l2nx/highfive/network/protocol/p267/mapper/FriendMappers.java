/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.friend.view.FriendAdded;
import app.l2nx.highfive.friend.view.FriendInvited;
import app.l2nx.highfive.friend.view.FriendPresenceChanged;
import app.l2nx.highfive.friend.view.FriendRemoved;
import app.l2nx.highfive.friend.view.FriendSaid;
import app.l2nx.highfive.friend.view.FriendsShown;
import app.l2nx.highfive.mail.view.MailFriendsShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendAddRequest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendListExtended;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendStatusPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.L2FriendSay;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class FriendMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(MailFriendsShown.class, FriendListExtended::new),
                shared(FriendInvited.class, event -> new FriendAddRequest(event.inviterName())),
                shared(FriendsShown.class, FriendList::new),
                shared(FriendAdded.class, event -> new FriendPacket(event.friend(), true)),
                shared(FriendRemoved.class, event -> new FriendPacket(event.friend(), false)),
                shared(FriendPresenceChanged.class, event -> new FriendStatusPacket(event.friend())),
                shared(FriendSaid.class, L2FriendSay::new));
    }
}
