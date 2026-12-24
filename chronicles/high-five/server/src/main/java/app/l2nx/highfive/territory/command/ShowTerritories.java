/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.command;

import app.l2nx.engine.core.session.command.Command;

/** Who holds the territories and their wards, for the map of the client. */
public record ShowTerritories() implements Command {
    public static final ShowTerritories INSTANCE = new ShowTerritories();
}
