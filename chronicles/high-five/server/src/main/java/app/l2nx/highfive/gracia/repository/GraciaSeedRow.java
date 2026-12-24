/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia.repository;

import app.l2nx.highfive.gracia.GraciaSeed;
import app.l2nx.highfive.gracia.SeedState;
import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("gracia_seeds")
@Builder(toBuilder = true)
public record GraciaSeedRow(@Id GraciaSeed seed, int stage, int kills, Instant stageBeganAt, Instant cycleEndsAt) {
    public static GraciaSeedRow of(GraciaSeed seed, SeedState state) {
        return GraciaSeedRow.builder()
                .seed(seed)
                .stage(state.stage())
                .kills(state.kills())
                .stageBeganAt(instantOrNull(state.stageBeganAt()))
                .cycleEndsAt(instantOrNull(state.cycleEndsAt()))
                .build();
    }

    public SeedState state() {
        return new SeedState(stage, kills, millisOrZero(stageBeganAt), millisOrZero(cycleEndsAt));
    }

    private static Instant instantOrNull(long millis) {
        return millis == 0 ? null : Instant.ofEpochMilli(millis);
    }

    private static long millisOrZero(Instant instant) {
        return instant == null ? 0 : instant.toEpochMilli();
    }
}
