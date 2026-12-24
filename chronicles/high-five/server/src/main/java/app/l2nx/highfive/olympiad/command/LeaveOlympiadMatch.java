/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.command;

import app.l2nx.engine.core.session.command.Command;

/** A viewer goes back to where they were. */
public record LeaveOlympiadMatch() implements Command {
    public static final LeaveOlympiadMatch INSTANCE = new LeaveOlympiadMatch();
}
