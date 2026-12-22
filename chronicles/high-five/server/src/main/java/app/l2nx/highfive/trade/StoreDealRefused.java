/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Player;

/** The customer has been told why and needs the list as it is now; the store may have closed meanwhile. */
public record StoreDealRefused(Player customer, Player owner) implements DomainEvent {}
