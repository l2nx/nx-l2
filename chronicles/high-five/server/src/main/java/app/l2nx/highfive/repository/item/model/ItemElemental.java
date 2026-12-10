/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import lombok.Builder;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param element an {@code Elementals} code, FIRE (0) to DARK (5)
 */
@Table("item_elementals")
@Builder(toBuilder = true)
public record ItemElemental(
        byte element, @Column("element_value") int value) {}
