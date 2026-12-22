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
 * A sound that comes from an object, unlike {@link SoundPlayed} and {@link MusicPlayed}.
 *
 * @param music the file is one of the client's {@code music} folder
 * @param source the handle of the object
 */
public record SoundPlayedAt(boolean music, String file, int source, int x, int y, int z)
        implements ViewEvent, CrowdEvent {
    public static SoundPlayedAt musicFrom(WorldObject source, String file) {
        return new SoundPlayedAt(true, file, source.getObjectId(), source.getX(), source.getY(), source.getZ());
    }

    /** @param place where it is heard from, which may be away from the object */
    public static SoundPlayedAt effectFrom(WorldObject source, Location place, String file) {
        return new SoundPlayedAt(false, file, source.getObjectId(), place.getX(), place.getY(), place.getZ());
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
