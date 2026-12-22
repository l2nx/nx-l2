/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.concurrent.ScheduledFuture;
import lombok.Getter;
import lombok.Setter;

/** The vitality of a player: it raises the experience for kills, which use it up. */
@Getter
@Setter
public final class VitalityReserve {
    public static final ComponentKey<VitalityReserve> KEY = ComponentKey.of(VitalityReserve.class);

    private float points;
    /** The recovery in a peace zone; {@code null} until the player enters the world, and while vitality is off. */
    private ScheduledFuture<?> recovery;

    public VitalityReserve(float points) {
        this.points = points;
    }
}
