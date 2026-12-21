/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.forum.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("topics")
@Builder(toBuilder = true)
public record TopicRow(
        @Id int id, int forumId, UUID characterId, String title, TopicType topicType, Instant createdAt) {}
