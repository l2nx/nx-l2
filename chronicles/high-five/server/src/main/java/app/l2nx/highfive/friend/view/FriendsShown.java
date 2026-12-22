/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The whole window of friends. */
public record FriendsShown(List<FriendView> friends) implements ViewEvent {
    public FriendsShown {
        friends = List.copyOf(friends);
    }
}
