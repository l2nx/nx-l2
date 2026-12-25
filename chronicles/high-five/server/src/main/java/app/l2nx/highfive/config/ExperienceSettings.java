/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What players gather.
 *
 * @param mostSp skill points one can have, -1 for no limit; who has more keeps them, and gets no more
 * @param mostXpBonus vitality, recommendations and skills together multiply experience at most so many times, 0 for no
 *     limit
 * @param mostSpBonus the same for skill points
 */
@Validated
@ConfigurationProperties("l2nx.experience")
public record ExperienceSettings(
        @DefaultValue("2000000000") @PositiveOrZero long mostSp,
        @DefaultValue("3.5") @PositiveOrZero double mostXpBonus,
        @DefaultValue("3.5") @PositiveOrZero double mostSpBonus) {
    public ExperienceSettings {
        if (mostSp == -1) {
            mostSp = Long.MAX_VALUE;
        }
    }
}
