/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.replication.CrowdEvent;
import java.time.Duration;
import lombok.Builder;

/**
 * The client looks at an object from another place for a while.
 *
 * @param target the handle of the object
 * @param yaw around the object, in degrees from where it looks
 * @param pitch above the horizon, in degrees
 * @param travel how long the camera takes to get there from where it was
 * @param turn how far it turns aside from the object, in degrees
 * @param rise the same upwards
 * @param wide with black bars above and below
 * @param relativeAngle 0 or 1; what the client does with it is not known
 * @param unknown 0 or 1; the last number of the packet, which nobody has a name for
 */
@Builder(toBuilder = true)
public record CameraMoved(
        int target,
        int distance,
        int yaw,
        int pitch,
        Duration travel,
        Duration stay,
        int turn,
        int rise,
        boolean wide,
        int relativeAngle,
        int unknown)
        implements ViewEvent, CrowdEvent {
    public static CameraMoved of(
            WorldObject target, int distance, int yaw, int pitch, int travelMillis, int stayMillis) {
        return builder()
                .target(target.getObjectId())
                .distance(distance)
                .yaw(yaw)
                .pitch(pitch)
                .travel(Duration.ofMillis(travelMillis))
                .stay(Duration.ofMillis(stayMillis))
                .build();
    }

    public CameraMoved turning(int turn, int rise) {
        return toBuilder().turn(turn).rise(rise).build();
    }

    public CameraMoved inWidescreen() {
        return toBuilder().wide(true).build();
    }

    public CameraMoved angled(int relativeAngle, int unknown) {
        return toBuilder().relativeAngle(relativeAngle).unknown(unknown).build();
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
