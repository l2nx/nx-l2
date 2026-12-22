/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** @param content {@code null} for none */
@Table("memos")
@Builder(toBuilder = true)
public record Memo(@Id Integer id, UUID accountId, String title, String content, Instant createdAt) {}
