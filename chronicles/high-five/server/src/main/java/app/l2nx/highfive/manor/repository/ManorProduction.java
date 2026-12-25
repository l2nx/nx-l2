/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("castle_manor_productions")
@Builder(toBuilder = true)
public record ManorProduction(@Id @Embedded.Nullable Key id, long amount, long startAmount, long price) {
    @Builder(toBuilder = true)
    public record Key(int castleId, int seedItemTemplateId, boolean nextPeriod) {}
}
