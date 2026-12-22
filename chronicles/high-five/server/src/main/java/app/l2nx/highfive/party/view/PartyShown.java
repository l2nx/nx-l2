/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import java.util.List;

/** The whole window, for a member who has just joined, or for all when the leader changes. The viewer is not in it. */
public record PartyShown(int leaderHandle, PartyDistributionType distribution, List<PartyMemberView> others)
        implements ViewEvent {
    public PartyShown {
        others = List.copyOf(others);
    }
}
