/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.Command;

/** Asked for by the map; the client may do so before the character is in the world. */
public record ShowFortresses() implements Command {
    public static final ShowFortresses INSTANCE = new ShowFortresses();
}
