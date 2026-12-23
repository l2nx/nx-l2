/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.Command;

/** The player has let the key go and looks this way now. */
public record EndTurn(int heading) implements Command {}
