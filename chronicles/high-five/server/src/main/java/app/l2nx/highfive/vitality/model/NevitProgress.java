/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.model;

import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * How far a player is on the way to the blessing of Nevit, and what is left of one.
 *
 * @param huntingSeconds of the hunting time of the day, already used
 * @param blessingSeconds what the blessing had left when it began or the player left the game; 0 without one
 */
@Builder(toBuilder = true)
public record NevitProgress(int points, int huntingSeconds, int blessingSeconds) {
    public static final ComponentKey<NevitProgress> KEY = ComponentKey.of(NevitProgress.class);
    public static final NevitProgress NONE = new NevitProgress(0, 0, 0);
}
