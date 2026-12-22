/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/**
 * A map sign, a throne or another fixed object.
 *
 * @param staticId of the static data
 * @param meshIndex 0 for the default textures, 1 for the alternate ones
 */
@Builder(toBuilder = true)
public record StaticObjectShown(int handle, int staticId, int meshIndex) implements ViewEvent, CrowdEvent {

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
