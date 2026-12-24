/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.WorldObject;
import java.time.Duration;
import lombok.Builder;

@Builder(toBuilder = true)
public record EarthquakeFelt(int x, int y, int z, int intensity, Duration duration) implements ViewEvent {
    public static EarthquakeFelt at(WorldObject center, int intensity, Duration duration) {
        return builder()
                .x(center.getX())
                .y(center.getY())
                .z(center.getZ())
                .intensity(intensity)
                .duration(duration)
                .build();
    }
}
