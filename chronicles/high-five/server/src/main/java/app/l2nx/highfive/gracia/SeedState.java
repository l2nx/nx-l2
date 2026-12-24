/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia;

import lombok.Builder;

/**
 * How far the players are with a seed.
 *
 * @param kills those that count in this stage, or the halls held in it
 * @param stageBeganAt in milliseconds of the wall clock; 0 for the first stage of all
 * @param cycleEndsAt when the first stage begins again, in the same; 0 for a seed without a cycle
 */
@Builder(toBuilder = true)
public record SeedState(int stage, int kills, long stageBeganAt, long cycleEndsAt) {
    public static final SeedState FIRST = new SeedState(1, 0, 0, 0);
}
