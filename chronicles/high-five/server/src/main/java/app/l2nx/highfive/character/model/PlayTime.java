/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.time.Instant;
import lombok.Builder;

/**
 * Since when a character is in memory, how long it was played before, and when it was in the game last.
 *
 * @param loadedAt game time in milliseconds
 * @param countedUntil the same; {@link #RUNNING} while the character is played
 * @param previousAccessAt when it left the game before this login, {@code null} for a character just created
 * @param lastAccessAt of this login, once the character left that of its logout
 */
@Builder(toBuilder = true)
public record PlayTime(
        long storedSeconds, long loadedAt, long countedUntil, Instant previousAccessAt, Instant lastAccessAt) {
    public static final long RUNNING = Long.MAX_VALUE;
    public static final ComponentKey<PlayTime> KEY = ComponentKey.of(PlayTime.class);
}
