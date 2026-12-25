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
 * pass, or a click of a player whose way is searched beside the loop. Meanwhile the creature stands or goes on as it went,
 * and then it is given the order again.
 *
 * @param intention what the creature was about; another one means that the order is out of date
 * @param pawnHandle the object it was sent to, 0 for a place
 * @param place where the object stood, or the place
 * @param request the search for a click, {@code null} for a monster
 */
@Builder(toBuilder = true)
record AwaitedWay(Intention intention, int pawnHandle, GeoPoint place, int offset, PathSearches.Request request) {
    static final ComponentKey<AwaitedWay> KEY = ComponentKey.of(AwaitedWay.class);
}
