/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;

/** Says where an object walks or stands. */
public interface MovementEvent extends ViewEvent, CrowdEvent {
    @Override
    default Kind crowdKind() {
        return Kind.MOVEMENT;
    }
}
