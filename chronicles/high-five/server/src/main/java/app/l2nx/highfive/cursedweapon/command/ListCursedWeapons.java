/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cursedweapon.command;

import app.l2nx.engine.core.session.command.Command;

public record ListCursedWeapons() implements Command {
    public static final ListCursedWeapons INSTANCE = new ListCursedWeapons();
}
