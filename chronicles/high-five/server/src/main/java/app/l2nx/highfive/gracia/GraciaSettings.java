/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.DayOfWeek;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** The three seeds of Gracia; the players are those of a command channel. */
@Validated
@ConfigurationProperties("l2nx.gracia")
public record GraciaSettings(
        @DefaultValue Destruction destruction,
        @DefaultValue Infinity infinity,
        @DefaultValue ErosionAttack erosionAttack,
        @DefaultValue ErosionDefence erosionDefence,
        @DefaultValue HeartAttack heartAttack,
        @DefaultValue HeartDefence heartDefence) {
    /**
     * The Seed of Destruction.
     *
     * @param tiatKills open the seed
     * @param openFor how long it stays open then
     * @param minLevel of a player who enters
     * @param minPlayers who enter together
     * @param maxPlayers who enter together
     */
    public record Destruction(
            @DefaultValue("10") @Positive int tiatKills,
            @DefaultValue("12h") @NotNull @DurationMin Duration openFor,
            @DefaultValue("75") @PositiveOrZero int minLevel,
            @DefaultValue("36") @PositiveOrZero int minPlayers,
            @DefaultValue("45") @PositiveOrZero int maxPlayers) {}

    /**
     * The Seed of Infinity.
     *
     * @param cohemenesKills end stage 1
     * @param ekimusKills end stage 2, and the seed is open for a day, which is stage 3
     * @param erosionDefences that are won end stage 4
     * @param cycleDay stage 1 begins again, whatever the stage was; what has been counted in it stays
     * @param cycleHour of that day, by the clock of the server
     */
    public record Infinity(
            @DefaultValue("10") @Positive int cohemenesKills,
            @DefaultValue("5") @Positive int ekimusKills,
            @DefaultValue("10") @Positive int erosionDefences,
            @DefaultValue("monday") @NotNull DayOfWeek cycleDay,
            @DefaultValue("12") @Min(0) @Max(23) int cycleHour) {}

    /**
     * The Hall of Erosion, to take it.
     *
     * @param minPlayers who enter together
     * @param maxPlayers who enter together
     */
    public record ErosionAttack(
            @DefaultValue("18") @PositiveOrZero int minPlayers,
            @DefaultValue("27") @PositiveOrZero int maxPlayers) {}

    /**
     * The Hall of Erosion, to hold it. How many of the undead go on retail is not known. One of them kills a seed in
     * 15 to 19 seconds, and one dead seed loses the run.
     *
     * @param minPlayers who enter together
     * @param maxPlayers who enter together
     * @param undead so many of them near a tumor that revives go to the nearest Unstable Seed of Generation
     * @param undeadInterval as many go again after it, a day at most, while the tumor lives
     */
    public record ErosionDefence(
            @DefaultValue("18") @PositiveOrZero int minPlayers,
            @DefaultValue("27") @PositiveOrZero int maxPlayers,
            @DefaultValue("1") @PositiveOrZero int undead,

            @DefaultValue("60s") @NotNull @DurationMin(seconds = 1) @DurationMax(days = 1)
            Duration undeadInterval) {}

    /**
     * The Heart of Infinity, to take it.
     *
     * @param minPlayers who enter together
     * @param maxPlayers who enter together
     */
    public record HeartAttack(
            @DefaultValue("18") @PositiveOrZero int minPlayers,
            @DefaultValue("27") @PositiveOrZero int maxPlayers) {}

    /**
     * The Heart of Infinity, to hold it.
     *
     * @param minPlayers who enter together
     * @param maxPlayers who enter together
     * @param devourerInterval between two Soul Devourers that go to Ekimus, 12 hours at most
     * @param devourerDelay is added to it for each tumor that is dead, 2 hours at most
     * @param devourerLimit the run is lost with this one that reaches him
     */
    public record HeartDefence(
            @DefaultValue("18") @PositiveOrZero int minPlayers,
            @DefaultValue("27") @PositiveOrZero int maxPlayers,

            @DefaultValue("60s") @NotNull @DurationMin(seconds = 1) @DurationMax(hours = 12)
            Duration devourerInterval,

            @DefaultValue("10s") @NotNull @DurationMin @DurationMax(hours = 2)
            Duration devourerDelay,

            @DefaultValue("20") @Positive int devourerLimit) {}
}
