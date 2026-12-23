/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * The last order of a monster that has to go around something, while the searches of others have taken the time of this
 * pass. The monster stands or goes on as it went, and is given the order again when its turn comes.
 *
 * @param intention what the monster was about; another one means that the order is out of date
 * @param pawnHandle the object it was sent to, 0 for a place
 * @param place where the object stood, or the place
 */
@Builder(toBuilder = true)
record AwaitedWay(Intention intention, int pawnHandle, GeoPoint place, int offset) {
    static final ComponentKey<AwaitedWay> KEY = ComponentKey.of(AwaitedWay.class);
}
