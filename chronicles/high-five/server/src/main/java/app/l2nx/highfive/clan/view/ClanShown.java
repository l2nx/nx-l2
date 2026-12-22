/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The whole window of the player's clan. */
public record ClanShown(ClanDetails clan, List<ClanSubunitView> subunits, List<ClanMemberView> members)
        implements ViewEvent {
    public ClanShown {
        subunits = List.copyOf(subunits);
        members = List.copyOf(members);
    }
}
