/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** How far a new private store stands from what is there already, or the towns fill up. */
@Validated
@ConfigurationProperties("l2nx.trade.private-store-distance")
public record PrivateStoreDistanceSettings(
        @DefaultValue("50") @PositiveOrZero int fromPlayer,
        @DefaultValue("100") @PositiveOrZero int fromNpc) {}
