/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The freight: things a player sends to another character of the account.
 *
 * @param slots the most things that wait for one character
 * @param price Adena for each thing sent
 */
@Validated
@ConfigurationProperties("l2nx.freight")
public record FreightSettings(
        @DefaultValue("200") @Positive int slots,
        @DefaultValue("1000") @PositiveOrZero int price) {}
