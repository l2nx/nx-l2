/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param rewardType 1 or 2, the kind of material the crop is exchanged for
 */
@Table("castle_manor_procurements")
@Builder(toBuilder = true)
public record ManorProcurement(
        @Id @Embedded.Nullable Key id, long amount, long startAmount, long price, int rewardType) {
    @Builder(toBuilder = true)
    public record Key(int castleId, int cropItemTemplateId, boolean nextPeriod) {}
}
