/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How many kinds of things a private store deals in. Skills add to them.
 *
 * @param dwarfSells the most a dwarf offers
 * @param othersSell the most every other race offers
 * @param dwarfBuys the most a dwarf looks for
 * @param othersBuy the most every other race looks for
 */
@Validated
@ConfigurationProperties("l2nx.trade.private-store-slots")
public record PrivateStoreSlotsSettings(
        @DefaultValue("4") @PositiveOrZero int dwarfSells,
        @DefaultValue("3") @PositiveOrZero int othersSell,
        @DefaultValue("5") @PositiveOrZero int dwarfBuys,
        @DefaultValue("4") @PositiveOrZero int othersBuy) {}
