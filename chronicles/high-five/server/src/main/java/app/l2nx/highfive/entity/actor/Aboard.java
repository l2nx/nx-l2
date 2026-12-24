/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import app.l2nx.highfive.entity.ComponentKey;

/** On which ship a player is, and where on its deck, from the middle of the ship. */
record Aboard(int vehicleHandle, int x, int y, int z) {
    static final ComponentKey<Aboard> KEY = ComponentKey.of(Aboard.class);
}
