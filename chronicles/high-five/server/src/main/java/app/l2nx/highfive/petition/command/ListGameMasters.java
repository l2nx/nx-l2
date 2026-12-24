/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition.command;

import app.l2nx.engine.core.session.command.Command;

/** Those who show themselves. */
public record ListGameMasters() implements Command {
    public static final ListGameMasters INSTANCE = new ListGameMasters();
}
