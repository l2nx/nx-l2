/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;

/**
 * Published when somebody has come into the party, left it, by whatever way, or leads it now, and when the party has come
 * into a command channel or left it.
 *
 * @param player who has come or gone, the former leader, or the leader when it is about the whole party
 */
public record PartyChanged(Party party, Player player) implements DomainEvent {}
