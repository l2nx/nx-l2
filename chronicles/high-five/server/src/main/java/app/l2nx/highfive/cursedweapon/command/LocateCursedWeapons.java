/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cursedweapon.command;

import app.l2nx.engine.core.session.command.Command;

/** Asked for by the map, again and again while it is open. */
public record LocateCursedWeapons() implements Command {
    public static final LocateCursedWeapons INSTANCE = new LocateCursedWeapons();
}
