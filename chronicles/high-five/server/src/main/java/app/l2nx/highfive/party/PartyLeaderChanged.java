/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Player;

/** Published when a member has taken over the party; both are still in it. */
public record PartyLeaderChanged(Player former, Player leader) implements DomainEvent {}
