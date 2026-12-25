/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The hashing of passwords, which takes a processor core for its time.
 *
 * @param maxConcurrentHashes hashes made at once, 0 for half of the available processors, at most 4
 * @param maxQueuedHashes hashes that may wait for a thread; one more is refused at once
 */
@Builder(toBuilder = true)
@Validated
@ConfigurationProperties("l2nx.password")
public record PasswordProperties(
        @PositiveOrZero int maxConcurrentHashes, @Positive int maxQueuedHashes) {
    private static final int MOST_BY_DEFAULT = 4;

    public int hashesAtOnce() {
        return hashesAtOnce(Runtime.getRuntime().availableProcessors());
    }

    /** The other half is for a game server beside: with all four taken by passwords its world stood for up to 381 ms. */
    int hashesAtOnce(int processors) {
        return maxConcurrentHashes > 0 ? maxConcurrentHashes : Math.clamp(processors / 2, 1, MOST_BY_DEFAULT);
    }
}
