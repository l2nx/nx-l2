/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.Command;

/** No title, and its usual colour. */
public record ResetTitle() implements Command {
    public static final ResetTitle INSTANCE = new ResetTitle();
}
