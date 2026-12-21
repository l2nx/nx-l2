/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("castle_trap_upgrades")
@Builder(toBuilder = true)
public record CastleTrapUpgrade(@Id @Embedded.Nullable Key id, int trapLevel) {
    /**
     * @param towerIndex the flame tower's index in the castle's siege settings
     */
    @Builder(toBuilder = true)
    public record Key(int castleId, int towerIndex) {}
}
