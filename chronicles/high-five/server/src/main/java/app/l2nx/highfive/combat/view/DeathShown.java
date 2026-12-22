/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.replication.CrowdEvent;
import java.util.Set;
import lombok.Builder;

/** @param sweepable the body gives something to who has spoiled it */
@Builder(toBuilder = true)
public record DeathShown(int handle, Set<RestartPoint> restartPoints, boolean sweepable)
        implements ViewEvent, CrowdEvent {

    @Override
    public Kind crowdKind() {
        return Kind.LIFE;
    }
}
