/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;

/** Somebody stands again, from death or from a feigned one. */
public record Revived(int handle) implements ViewEvent, CrowdEvent {

    @Override
    public Kind crowdKind() {
        return Kind.LIFE;
    }
}
