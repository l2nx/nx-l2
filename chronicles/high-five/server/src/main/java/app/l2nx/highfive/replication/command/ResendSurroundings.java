/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.command;

import app.l2nx.engine.core.session.command.Command;

/** The client lost what it knows of the world around: it is told all of it again. */
public record ResendSurroundings() implements Command {
    public static final ResendSurroundings INSTANCE = new ResendSurroundings();
}
