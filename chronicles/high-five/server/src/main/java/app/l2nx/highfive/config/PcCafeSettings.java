/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.Range;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * PC Cafe points, which players spend in special shops. The client shows them only with {@code UsePCBangPoint=true} under
 * {@code [Localize]} in its {@code l2.ini}.
 *
 * @param enabled whether players get any
 * @param onlyPremium whether only those with premium get them
 * @param mostPoints that a player can have
 * @param earnedBy {@code time} in the game, as in the official game, or {@code experience} from kills
 * @param random whether each time gives anything between half the points and all of them
 * @param doubleChance how often it gives twice as many, in percent
 */
@Validated
@ConfigurationProperties("l2nx.pc-cafe")
public record PcCafeSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("true") boolean onlyPremium,
        @DefaultValue("200000") @PositiveOrZero int mostPoints,
        @DefaultValue("time") @NotNull EarnedBy earnedBy,
        @DefaultValue("false") boolean random,
        @DefaultValue("1") @Range(max = 100) int doubleChance,
        @DefaultValue Time time,
        @DefaultValue Experience experience) {
    public enum EarnedBy {
        TIME,
        EXPERIENCE
    }

    /**
     * Points for time.
     *
     * @param every so long in the game, counted from the entry; a change holds for who enters after it
     * @param points each time
     */
    public record Time(
            @DefaultValue("5m") @NotNull @DurationMin(seconds = 1)
            Duration every,

            @DefaultValue("10") @Positive int points) {}

    /**
     * Points for experience.
     *
     * @param rate so many times one point for each 10,000 experience
     * @param leastChance how often a kill that is worth less than a point gives one all the same, in percent
     */
    public record Experience(
            @DefaultValue("1") @PositiveOrZero double rate,
            @DefaultValue("50") @Range(max = 100) int leastChance) {}
}
