/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/**
 * @param handle of the creature
 * @param gesture the number the client knows it by, different for each kind of creature
 */
@Builder(toBuilder = true)
public record GestureShown(int handle, int gesture) implements ViewEvent, CrowdEvent {
    public static final int LEVEL_UP = 2122;

    public static GestureShown of(WorldObject creature, int gesture) {
        return new GestureShown(creature.getObjectId(), gesture);
    }

    @Override
    public Kind crowdKind() {
        return Kind.GESTURE;
    }
}
