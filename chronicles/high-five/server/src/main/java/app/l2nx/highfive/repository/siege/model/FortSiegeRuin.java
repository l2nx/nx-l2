/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** A gate that has fallen in a siege under way. */
@Table("fort_siege_ruins")
@Builder(toBuilder = true)
public record FortSiegeRuin(@Id @Embedded.Nullable Key id) {
    @Builder(toBuilder = true)
    public record Key(int fortId, int doorId) {}
}
