/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.Command;

/** @param residenceId of a castle, or of a clan hall that is won by a siege */
public record ShowSiegeAttackers(int residenceId) implements Command {}
