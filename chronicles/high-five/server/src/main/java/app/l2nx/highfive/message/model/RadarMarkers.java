/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Builder;
import lombok.Getter;

/** The places a player is shown the way to; there while there is one. */
@Getter
public final class RadarMarkers {
    public static final ComponentKey<RadarMarkers> KEY = ComponentKey.of(RadarMarkers.class);

    private final Set<Marker> markers = new LinkedHashSet<>();

    @Builder(toBuilder = true)
    public record Marker(int x, int y, int z) {}
}
