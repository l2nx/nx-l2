/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.party.model.PartyInvitation;

/** What a player offers with an invitation to a party, kept until the invited one answers. */
public final class PartyInvitations {
    private PartyInvitations() {}

    public static void offer(Player inviter, PartyDistributionType distribution) {
        PartyInvitation.KEY.attach(inviter, new PartyInvitation(distribution));
    }

    /** @return {@code null} when the player offered nothing yet */
    public static PartyDistributionType offeredBy(Player inviter) {
        final PartyInvitation invitation = PartyInvitation.KEY.get(inviter);
        return invitation == null ? null : invitation.distribution();
    }
}
