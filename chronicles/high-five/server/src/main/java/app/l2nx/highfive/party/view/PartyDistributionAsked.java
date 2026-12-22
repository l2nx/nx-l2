/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.groups.PartyDistributionType;

/** The leader proposes another way of sharing loot, and the client waits for the vote of its player. */
public record PartyDistributionAsked(String leaderName, PartyDistributionType distribution) implements ViewEvent {}
