/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import lombok.Builder;
import org.springframework.data.relational.core.mapping.Table;

@Table("item_variables")
@Builder(toBuilder = true)
public record ItemVariable(String name, String content) {}
