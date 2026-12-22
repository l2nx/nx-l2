/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/** @param emitter id of an effect that is part of the client's map */
@Builder(toBuilder = true)
public record EmitterSwitched(int emitter, boolean on) implements ViewEvent, CrowdEvent {

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
