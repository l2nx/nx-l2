/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import java.util.List;
import lombok.Builder;

/** @param handles one per layer: a high fence is several objects in one place */
@Builder(toBuilder = true)
public record FenceShown(List<Integer> handles, FenceState state, int x, int y, int z, int width, int length)
        implements ViewEvent {
    public FenceShown {
        handles = List.copyOf(handles);
    }
}
