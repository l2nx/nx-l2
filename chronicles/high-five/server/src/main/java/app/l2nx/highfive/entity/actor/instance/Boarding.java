/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.highfive.entity.ComponentKey;

/**
 * A player on its way from the pier to the deck of a boat.
 *
 * @param x where the server leaves the player meanwhile
 * @param y as {@code x}
 * @param units the way it has to the deck
 * @param sinceGameMillis when it set out
 * @param told whether its client has been told that it is ashore, as the time is over
 */
record Boarding(int boatHandle, int x, int y, double units, long sinceGameMillis, long untilGameMillis, boolean told) {
    static final ComponentKey<Boarding> KEY = ComponentKey.of(Boarding.class);
}
