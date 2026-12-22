/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.groups.PartyDistributionType;

/** A new member, without a summon: that one follows as {@link PartySummonShown}. */
public record PartyMemberJoined(int leaderHandle, PartyDistributionType distribution, PartyMemberView member)
        implements ViewEvent {}
