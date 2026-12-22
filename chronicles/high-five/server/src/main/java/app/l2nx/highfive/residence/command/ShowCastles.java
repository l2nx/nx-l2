/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.Command;

/** Asked for by the map. */
public record ShowCastles() implements Command {
    public static final ShowCastles INSTANCE = new ShowCastles();
}
