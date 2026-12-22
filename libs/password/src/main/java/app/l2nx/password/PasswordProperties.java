/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

import jakarta.validation.constraints.Positive;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** @param maxQueuedHashes hashes that may wait for a thread; one more is refused at once */
@Builder(toBuilder = true)
@Validated
@ConfigurationProperties("l2nx.password")
public record PasswordProperties(
        @Positive int maxConcurrentHashes, @Positive int maxQueuedHashes) {}
