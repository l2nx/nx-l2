/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.account.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** What the item mall takes. An account without points has no row. */
@Table("account_prime_points")
@Builder(toBuilder = true)
public record AccountPrimePoints(@Id UUID accountId, long points) {}
