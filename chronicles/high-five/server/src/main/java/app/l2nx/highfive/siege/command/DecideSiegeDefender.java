/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.Command;

/** The owner of the castle lets a clan defend it, or sends it away. */
public record DecideSiegeDefender(int castleId, int clanId, boolean approved) implements Command {}
