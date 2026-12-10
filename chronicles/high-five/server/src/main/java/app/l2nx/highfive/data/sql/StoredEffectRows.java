/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import app.l2nx.highfive.mechanics.skill.StoredEffect;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;

/**
 * Stored effects as rows: either as durations, or as game-time anchors (the effect's end and tick origin) read
 * against the game time of the save that wrote them. Anchors stay the same while the effect runs, so a save of a
 * running effect rewrites no row; game time restarts with the process, so anchors are only ever compared with a save
 * time written in the same save.
 */
@Slf4j
public final class StoredEffectRows {
    private StoredEffectRows() {}

    /** @return {@code null} for an effect without a duration */
    public static Long endsAt(StoredEffect stored, long savedAt) {
        return stored.remainingMillis() == null ? null : savedAt + stored.remainingMillis();
    }

    public static long tickOrigin(StoredEffect stored, long savedAt) {
        return savedAt - stored.tickPhaseMillis();
    }

    /**
     * @param endsAt {@code null} for an effect without a duration
     * @param savedAt {@code null} when the owner's row has no save time, which makes the row corrupt
     */
    public static Optional<StoredEffect> readAnchors(
            Long endsAt, long tickOrigin, Long savedAt, int ownerId, int skillId) {
        if (savedAt == null) {
            log.warn("Skipped stored effect of owner {} skill {}: no save time", ownerId, skillId);
            return Optional.empty();
        }

        return read(endsAt == null ? null : endsAt - savedAt, savedAt - tickOrigin, ownerId, skillId);
    }

    /**
     * Skips a row that breaks the {@link StoredEffect} invariants, so one corrupt row does not abort the restore of the
     * owner's other effects.
     *
     * @param remainingMillis {@code null} for an effect without a time limit
     * @param ownerId the character id, or the control item id of a pet
     */
    public static Optional<StoredEffect> read(Long remainingMillis, long tickPhaseMillis, int ownerId, int skillId) {
        try {
            return Optional.of(StoredEffect.builder()
                    .remainingMillis(remainingMillis)
                    .tickPhaseMillis(tickPhaseMillis)
                    .build());
        } catch (IllegalArgumentException e) {
            log.warn("Skipped stored effect of owner {} skill {}: {}", ownerId, skillId, e.getMessage());
            return Optional.empty();
        }
    }
}
