/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.highfive.entity.ComponentKey;

/** A player on its way from the pier to the deck of a boat. */
record Boarding(long untilGameMillis) {
    static final ComponentKey<Boarding> KEY = ComponentKey.of(Boarding.class);
}
