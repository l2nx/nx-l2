/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.replication.CrowdEvent;

/**
 * A sound that comes from an object, unlike {@link SoundPlayed}.
 *
 * @param file as in {@link SoundPlayed}
 * @param source the handle of the object
 */
public record SoundPlayedAt(String file, int source, int x, int y, int z) implements ViewEvent, CrowdEvent {
    public static SoundPlayedAt from(WorldObject source, String file) {
        return new SoundPlayedAt(file, source.getObjectId(), source.getX(), source.getY(), source.getZ());
    }

    /** @param place where it is heard from, which may be away from the object */
    public static SoundPlayedAt from(WorldObject source, Location place, String file) {
        return new SoundPlayedAt(file, source.getObjectId(), place.getX(), place.getY(), place.getZ());
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
