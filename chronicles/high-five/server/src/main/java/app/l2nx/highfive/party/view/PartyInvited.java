/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.groups.PartyDistributionType;

/** Somebody asks the viewer into a party, and the client waits for the answer. */
public record PartyInvited(String inviterName, PartyDistributionType distribution) implements ViewEvent {}
