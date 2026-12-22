/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.highfive.world.view.PlaceView;

public sealed interface Destination {
    record Point(int x, int y, int z) implements Destination {}

    /** @param distance at which the object stops before the target */
    record Target(int handle, int distance, PlaceView place) implements Destination {}
}
