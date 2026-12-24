/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.Command;

/** Of every fortress that is fought for now. */
public record ShowFortressSieges() implements Command {
    public static final ShowFortressSieges INSTANCE = new ShowFortressSieges();
}
