/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** A clan registered for a fort siege. Rows hold only their key. */
@Table("fort_siege_clans")
public record FortSiegeClan(@Id @Embedded.Nullable Key id) {
    @Builder(toBuilder = true)
    public record Key(int fortId, UUID clanId) {}
}
