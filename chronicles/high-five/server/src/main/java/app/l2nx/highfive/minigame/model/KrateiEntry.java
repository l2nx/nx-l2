/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;

/** The arena of Kratei's Cube a player is registered for, until the match ends or the player leaves it. */
public record KrateiEntry(KrateiArena arena) {
    public static final ComponentKey<KrateiEntry> KEY = ComponentKey.of(KrateiEntry.class);
}
