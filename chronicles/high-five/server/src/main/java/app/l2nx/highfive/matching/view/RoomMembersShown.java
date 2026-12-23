/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

public record RoomMembersShown(RoomStanding viewer, List<Member> members) implements ViewEvent {
    public RoomMembersShown {
        members = List.copyOf(members);
    }

    public record Member(int handle, SeekingPlayer player, RoomStanding standing) {}
}
