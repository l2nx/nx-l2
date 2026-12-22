/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.shortcut.Macro;

/** Adds a macro or replaces the one with its id. */
public record SaveMacro(Macro macro) implements Command {}
