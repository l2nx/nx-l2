/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/** @param seat id of a throne or a chair in the static data of the client */
@Builder(toBuilder = true)
public record SeatTaken(int handle, int seat) implements ViewEvent, CrowdEvent {
    @Override
    public Kind crowdKind() {
        return Kind.LIFE;
    }
}
