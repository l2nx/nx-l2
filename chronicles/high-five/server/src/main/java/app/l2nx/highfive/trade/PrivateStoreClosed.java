/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Player;

public record PrivateStoreClosed(Player player) implements DomainEvent {}
