/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.party.PartyAnswer;

/**
 * What has become of the invitation of the viewer.
 *
 * @param distribution how the party shares loot, {@code null} when nobody has joined
 */
public record PartyInvitationAnswered(PartyAnswer answer, PartyDistributionType distribution) implements ViewEvent {}
