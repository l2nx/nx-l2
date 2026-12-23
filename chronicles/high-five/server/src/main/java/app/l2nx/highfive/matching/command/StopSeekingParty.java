/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.Command;

public record StopSeekingParty() implements Command {
    public static final StopSeekingParty INSTANCE = new StopSeekingParty();
}
