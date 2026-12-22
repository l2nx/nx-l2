/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.entity.groups.PartyDistributionType;

/** @param distribution for a party that begins with the answer; {@code null} for one the server does not know */
public record InviteToParty(String name, PartyDistributionType distribution) implements Command {}
