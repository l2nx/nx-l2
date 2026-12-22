/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.entity.groups.PartyDistributionType;

/** @param distribution {@code null} when the client named one that does not exist */
public record ProposePartyDistribution(PartyDistributionType distribution) implements Command {}
