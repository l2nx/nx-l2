/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/**
 * For those who see the player.
 *
 * @param place of the player
 */
@Builder(toBuilder = true)
public record TargetSelected(int handle, int targetHandle, PlaceView place) implements ViewEvent, CrowdEvent {
    @Override
    public Kind crowdKind() {
        return Kind.TARGET;
    }
}
