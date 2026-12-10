/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.account.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("account_variables")
@Builder(toBuilder = true)
public record AccountVariable(@Id @Embedded.Nullable Key id, String content) {
    @Builder(toBuilder = true)
    public record Key(UUID accountId, String name) {}
}
