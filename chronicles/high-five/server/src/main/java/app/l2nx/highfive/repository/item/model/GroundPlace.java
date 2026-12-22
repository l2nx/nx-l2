/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Where an item lies that the ground gets back after a restart.
 *
 * @param droppedAt {@code null} for an item exempt from auto-destroy
 */
@Table("ground_items")
@Builder(toBuilder = true)
public record GroundPlace(
        int x,
        int y,
        int z,
        Instant droppedAt,
        @Column("protected") boolean protectedItem) {}
