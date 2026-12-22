/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.Command;

/** @param format the client the mapping belongs to: each client reads its own layout only */
public record LoadKeyMapping(String format) implements Command {}
