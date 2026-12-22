/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;

/** The main cast of a creature has ended before its time. */
public record CastCancelled(int handle) implements ViewEvent, CrowdEvent {
    @Override
    public Kind crowdKind() {
        return Kind.END;
    }
}
