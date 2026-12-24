/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Player;

/** Published when a player has left its open store to itself: the character stays in the world without a client. */
public record OfflineTradeStarted(Player player) implements DomainEvent {}
