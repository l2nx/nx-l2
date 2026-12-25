/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Vitality, which raises the experience for kills and is used up by them. How much is in {@code l2nx.rates.vitality}.
 *
 * @param enabled whether there is any; who is in the game when it begins recovers in peace zones only after the next login
 * @param recoversAway whether it also comes back while a player is not in the game
 * @param firstPoints of a new character, 20000 for a full one
 */
@Validated
@ConfigurationProperties("l2nx.vitality")
public record VitalitySettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("true") boolean recoversAway,

        @DefaultValue("20000") @Min(Vitality.MIN_POINTS) @Max(Vitality.MAX_POINTS)
        int firstPoints) {}
