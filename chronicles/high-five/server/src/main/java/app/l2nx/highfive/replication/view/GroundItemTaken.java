/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.world.view.PlaceView;

/** Somebody bends down for an item; that it is gone is a {@link Despawned} of its own. */
public record GroundItemTaken(int handle, int byHandle, PlaceView place) implements ViewEvent, CrowdEvent {
    @Override
    public Kind crowdKind() {
        return Kind.GESTURE;
    }
}
