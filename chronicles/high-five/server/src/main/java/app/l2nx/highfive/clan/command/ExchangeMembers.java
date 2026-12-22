/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * Two members change places.
 *
 * @param subunit where the first one goes, 0 for the main unit
 * @param otherName who is there now, {@code null} when nobody was chosen
 */
public record ExchangeMembers(String memberName, int subunit, String otherName) implements Command {}
