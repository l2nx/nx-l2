/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The Death Penalty, which weakens a player until it is taken away.
 *
 * @param chance in percent, that a death by a monster, or by a player while the dead one has karma, makes it worse
 */
@Validated
@ConfigurationProperties("l2nx.death-penalty")
public record DeathPenaltySettings(
        @DefaultValue("20") @Min(0) @Max(100) int chance) {}
