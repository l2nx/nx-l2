/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.actor.Vehicle;

/** What a dock does with the airships of clans that come into its zone. */
public interface DockKeeper {
    /** At every step of an airship in the zone, until it lies in the dock. */
    void arrived(Vehicle airship);

    /** Under way, by a teleport, or out of the world. */
    void left(Vehicle airship);
}
