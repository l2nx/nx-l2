/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.world.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

/**
 * A petition feedback as stored, keyed in memory before its first insert attempt.
 *
 * @param gmCharacterId {@code null} when the rated GM character is gone
 * @param rating client value, 0 (very poor) to 4 (very good)
 */
@Builder(toBuilder = true)
public record PetitionFeedbackRow(
        UUID id, UUID characterId, UUID gmCharacterId, int rating, String message, Instant createdAt) {}
