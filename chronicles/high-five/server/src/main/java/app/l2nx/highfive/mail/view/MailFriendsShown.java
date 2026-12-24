/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.friend.view.FriendView;
import java.util.List;

/** The friends the window of a new letter offers. */
public record MailFriendsShown(List<FriendView> friends) implements ViewEvent {
    public MailFriendsShown {
        friends = List.copyOf(friends);
    }
}
