/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.highfive.replication.view.CrowdViewEvent;

/** Says where an object walks or stands. */
public interface MovementEvent extends CrowdViewEvent {
    @Override
    default Kind crowdKind() {
        return Kind.MOVEMENT;
    }
}
