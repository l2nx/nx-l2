/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.account.model;

import app.l2nx.highfive.security.ClientHardware;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** What the client of an account has reported last. */
@Table("account_hardware")
@Builder(toBuilder = true)
public record AccountHardware(
        @Id UUID accountId, @Embedded.Nullable ClientHardware hardware) {}
