/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.command;

import app.l2nx.engine.core.session.command.Command;

/** The client wants to know whether the account has a second password, before it lets a character in. */
public record AskSecondaryPassword() implements Command {
    public static final AskSecondaryPassword INSTANCE = new AskSecondaryPassword();
}
