/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import lombok.Builder;

/** @param held what the bag holds of the goods and of adena once the deal is done, by template */
@Builder(toBuilder = true)
public record Deal(SaleKind kind, Map<Integer, Long> held) {}
