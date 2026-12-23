/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** Who is in one party of the command channel. */
public record ChannelPartyShown(List<Member> members) implements ViewEvent {
    public ChannelPartyShown {
        members = List.copyOf(members);
    }

    public record Member(String name, int handle, int classId) {}
}
