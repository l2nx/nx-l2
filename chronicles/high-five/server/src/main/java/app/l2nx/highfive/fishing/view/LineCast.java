/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.mechanics.fishing.FishGroup;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

@Builder(toBuilder = true)
public record LineCast(int handle, FishGroup fishGroup, Location bait, boolean nightLure)
        implements ViewEvent, CrowdEvent {

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
