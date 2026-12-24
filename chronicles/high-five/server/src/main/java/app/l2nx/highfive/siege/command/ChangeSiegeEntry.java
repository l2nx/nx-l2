/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.siege.SiegeEntry;

/** @param residenceId of a castle, or of a clan hall that is won by a siege */
public record ChangeSiegeEntry(int residenceId, SiegeEntry entry) implements Command {}
