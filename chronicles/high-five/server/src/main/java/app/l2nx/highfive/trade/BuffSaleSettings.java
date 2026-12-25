/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Players sell their buffs to others: {@code .sellbuff} opens the shop.
 *
 * @param enabled whether they do
 * @param mpMultiplier so many times the MP a buff costs its seller otherwise
 * @param paymentItem id of what the buyer pays with
 * @param minPrice of one buff
 * @param maxPrice of one buff
 * @param maxBuffs one player may offer
 */
@Validated
@ConfigurationProperties("l2nx.trade.buff-sale")
public record BuffSaleSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("1") @PositiveOrZero int mpMultiplier,
        @DefaultValue("57") @Positive int paymentItem,
        @DefaultValue("100000") @PositiveOrZero long minPrice,
        @DefaultValue("100000000") @PositiveOrZero long maxPrice,
        @DefaultValue("20") @PositiveOrZero int maxBuffs) {}
