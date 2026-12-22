/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

public sealed interface Destination {
    @Builder(toBuilder = true)
    record Point(int x, int y, int z) implements Destination {}

    /** @param distance at which the object stops before the target */
    @Builder(toBuilder = true)
    record Target(int handle, int distance, PlaceView place) implements Destination {}
}
