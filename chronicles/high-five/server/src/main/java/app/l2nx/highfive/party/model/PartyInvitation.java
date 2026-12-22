/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.groups.PartyDistributionType;

/** The way of sharing loot a player offered with the last invitation to a new party. */
public record PartyInvitation(PartyDistributionType distribution) {
    public static final ComponentKey<PartyInvitation> KEY = ComponentKey.of(PartyInvitation.class);
}
