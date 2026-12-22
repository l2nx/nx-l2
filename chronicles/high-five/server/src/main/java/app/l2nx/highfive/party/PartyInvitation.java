/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.request.PlayerRequest;

/**
 * @param party the one to join, {@code null} when it begins with the answer
 * @param distribution how the party shares loot, as the invited player was told
 */
public record PartyInvitation(Party party, PartyDistributionType distribution) implements PlayerRequest {
    /** Not when the inviter is in another party by now. When theirs is gone, a new one begins and keeps the promise. */
    public boolean stillHoldsFor(Party partyOfTheInviter) {
        return (partyOfTheInviter == null) || (partyOfTheInviter == party);
    }
}
