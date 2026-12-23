/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

public record ChannelShown(String leaderName, int members, List<ChannelPartyView> parties) implements ViewEvent {
    public ChannelShown {
        parties = List.copyOf(parties);
    }
}
