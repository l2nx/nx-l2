/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.command;

import app.l2nx.engine.core.session.command.Command;

/** A viewer of a siege goes back to where they were. */
public record LeaveObservation() implements Command {
    public static final LeaveObservation INSTANCE = new LeaveObservation();
}
