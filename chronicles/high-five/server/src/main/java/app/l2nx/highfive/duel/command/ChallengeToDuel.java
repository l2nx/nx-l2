/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.command;

import app.l2nx.engine.core.session.command.Command;

/** @param party whether the whole party of the player fights that of the opponent */
public record ChallengeToDuel(String opponent, boolean party) implements Command {}
