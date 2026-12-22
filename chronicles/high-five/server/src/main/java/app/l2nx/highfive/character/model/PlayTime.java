/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.model;

import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * Since when a character is in memory, and how long it was played before.
 *
 * @param loadedAt game time in milliseconds
 * @param countedUntil the same; {@link #RUNNING} while the character is played
 */
@Builder(toBuilder = true)
public record PlayTime(long storedSeconds, long loadedAt, long countedUntil) {
    public static final long RUNNING = Long.MAX_VALUE;
    public static final ComponentKey<PlayTime> KEY = ComponentKey.of(PlayTime.class);
}
