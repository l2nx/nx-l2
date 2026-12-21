/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * An item lying on the ground, kept over a restart.
 *
 * @param droppedAt {@code null} for an item exempt from auto-destroy
 */
@Table("ground_items")
@Builder(toBuilder = true)
public record GroundItem(
        @Id UUID id,
        int itemTemplateId,
        long count,
        int enchantLevel,
        int x,
        int y,
        int z,
        Instant droppedAt,
        @Column("protected") boolean protectedItem) {}
