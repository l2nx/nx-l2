/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.entity.actor.Player;

/** Published when a player has accepted the invitation into a party and is in it. */
public record PartyJoined(Player player, Player inviter) implements DomainEvent {}
