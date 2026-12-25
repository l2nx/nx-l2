/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

/** A prime shop purchase, keyed in memory before its first insert attempt. */
@Builder(toBuilder = true)
public record PrimeShopTransaction(UUID id, UUID characterId, int productId, int quantity, Instant purchasedAt) {}
