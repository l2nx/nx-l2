/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.PartyDistributionType;

/** What a player offers with an invitation to a party, kept until the invited one answers. */
public final class PartyInvitations {
    private static final ComponentKey<PartyInvitation> PARTY_INVITATION = ComponentKey.of(PartyInvitation.class);

    private PartyInvitations() {}

    public static void offer(Player inviter, PartyDistributionType distribution) {
        PARTY_INVITATION.attach(inviter, new PartyInvitation(distribution));
    }

    /** The player has invited somebody. */
    public static PartyDistributionType offeredBy(Player inviter) {
        return PARTY_INVITATION.get(inviter).distribution();
    }

    /** The way of sharing loot a player offered with the last invitation to a party. */
    private record PartyInvitation(PartyDistributionType distribution) {}
}
