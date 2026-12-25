/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.world.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param rewarded the winner took the reward; always {@code false} for an entry of the running period
 */
@Table("fishing_championship_entries")
@Builder(toBuilder = true)
public record FishingChampionshipEntry(
        @Id @Embedded.Nullable Key id, double fishLength, boolean rewarded) {
    /**
     * @param winner {@code false} for an entry of the running period, {@code true} for a winner of the previous one
     */
    @Builder(toBuilder = true)
    public record Key(UUID characterId, boolean winner) {}
}
