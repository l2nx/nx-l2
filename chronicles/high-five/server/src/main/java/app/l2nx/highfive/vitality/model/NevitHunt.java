/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.concurrent.ScheduledFuture;

/**
 * The hunting time of the player runs: from the first experience outside a peace zone to the next tick, which lasts as
 * long as the player exists.
 */
public record NevitHunt(ScheduledFuture<?> tick) {
    public static final ComponentKey<NevitHunt> KEY = ComponentKey.of(NevitHunt.class);
}
