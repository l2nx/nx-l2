/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.Command;

/** @param masterHandle {@link #THE_SELECTED} for a client that names nobody */
public record ShowWorkshop(int masterHandle) implements Command {
    public static final int THE_SELECTED = 0;
}
