/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.command;

import app.l2nx.engine.core.session.command.Command;

/** The first page of the community board. */
public record OpenBoard() implements Command {
    public static final OpenBoard INSTANCE = new OpenBoard();
}
