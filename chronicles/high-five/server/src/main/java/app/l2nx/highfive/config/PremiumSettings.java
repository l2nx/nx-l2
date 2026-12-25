/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A premium status that players have for a time. An administrator gives it with {@code //premium_menu}, and {@code .premium}
 * shows it. What it is worth is in {@code l2nx.premium.rates}.
 *
 * @param enabled whether there is one
 * @param accountWide whether it counts for all characters of the account, and not only for the one that has it
 */
@Validated
@ConfigurationProperties("l2nx.premium")
public record PremiumSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("true") boolean accountWide) {}
