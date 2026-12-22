/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.Command;

/** @param position counted over all pages */
public record RemoveShortcut(int position) implements Command {}
