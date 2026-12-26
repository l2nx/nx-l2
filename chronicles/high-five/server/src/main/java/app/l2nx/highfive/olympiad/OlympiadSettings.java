/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad;

import app.l2nx.highfive.item.ItemAmount;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.hibernate.validator.constraints.Range;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The Grand Olympiad. The defaults are those of the official game.
 *
 * @param enabled whether it is held
 * @param monthlyWinnersShown the tables show the last month, else how it stands now
 */
@Validated
@ConfigurationProperties("l2nx.olympiad")
public record OlympiadSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("true") boolean monthlyWinnersShown,
        @DefaultValue Schedule schedule,
        @DefaultValue OwnPeriod ownPeriod,
        @DefaultValue Participants participants,
        @DefaultValue Match match,
        @DefaultValue Points points,
        @DefaultValue WeeklyMatches weeklyMatches,
        @DefaultValue Rewards rewards,
        @DefaultValue Passes passes) {
    /**
     * When matches are held.
     *
     * @param start of the matches of a day, by the clock of the server
     * @param length of the matches of a day; the registration closes ten minutes before the end
     * @param validation after the end of a period, before the next one begins
     * @param week after it nobles get their weekly points and may fight again
     */
    public record Schedule(
            @DefaultValue("18:00") @NotNull LocalTime start,

            @DefaultValue("6h") @NotNull @DurationMin(minutes = 10, inclusive = false)
            Duration length,

            @DefaultValue("24h") @NotNull @DurationMin Duration validation,

            @DefaultValue("7d") @NotNull @DurationMin(seconds = 1)
            Duration week) {}

    /**
     * Another length than from one first day of a month to the next.
     *
     * @param enabled whether the rest of this group counts
     * @param unit of the length
     * @param count so many units; at least 7 when the unit is a day
     * @param days on which matches are held
     */
    public record OwnPeriod(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("month") @NotNull Unit unit,
            @DefaultValue("1") @Positive int count,

            @DefaultValue({"monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"})
            Set<DayOfWeek> days) {
        public OwnPeriod {
            if (enabled && (unit == Unit.DAY) && (count < 7)) {
                throw new IllegalArgumentException("a period in days lasts at least 7 of them, not " + count);
            }
            if (days.isEmpty()) {
                throw new IllegalArgumentException("matches need a day to be held on");
            }
        }

        public enum Unit {
            DAY,
            WEEK,
            MONTH
        }
    }

    /**
     * How many have to register before a match can be drawn.
     *
     * @param classed for a match within a class
     * @param nonClassed for a match between classes
     * @param teams of three
     * @param shownUpTo who asks reads "fewer" or "more than" this number, 0 for the number itself
     */
    public record Participants(
            @DefaultValue("11") @PositiveOrZero int classed,
            @DefaultValue("11") @PositiveOrZero int nonClassed,
            @DefaultValue("6") @PositiveOrZero int teams,
            @DefaultValue("100") @PositiveOrZero int shownUpTo) {}

    /**
     * One match.
     *
     * @param buffs a noble may take before it
     * @param teleportAfter it is announced to those who fight
     * @param length after which nobody has won
     * @param announced by the managers of the Olympiad in the towns
     * @param logged with its outcome
     * @param forbiddenItems ids; who wears one has it in the bag then
     * @param blessedSpiritshotsBarred whether they do not work
     * @param enchantLimit items count as enchanted no higher, -1 for no limit
     */
    public record Match(
            @DefaultValue("5") @PositiveOrZero int buffs,
            @DefaultValue("120s") @NotNull @DurationMin Duration teleportAfter,

            @DefaultValue("5m") @NotNull @DurationMin(seconds = 1)
            Duration length,

            @DefaultValue("true") boolean announced,
            @DefaultValue("false") boolean logged,
            @DefaultValue Set<Integer> forbiddenItems,
            @DefaultValue("false") boolean blessedSpiritshotsBarred,
            @DefaultValue("-1") @Min(-1) int enchantLimit) {}

    /**
     * The points of a noble.
     *
     * @param start of who becomes a noble
     * @param weekly added each week
     * @param maxPerMatch won or lost
     * @param dividerClassed the loser pays the points of the weaker side divided by it
     * @param dividerNonClassed the same in matches between classes
     */
    public record Points(
            @DefaultValue("10") @Range(max = 10_000) int start,
            @DefaultValue("10") @Range(max = 10_000) int weekly,
            @DefaultValue("10") @Range(max = 10_000) int maxPerMatch,
            @DefaultValue("5") @Positive int dividerClassed,
            @DefaultValue("5") @Positive int dividerNonClassed) {}

    /**
     * How many a noble may fight in a week.
     *
     * @param total of all kinds
     * @param nonClassed between classes
     * @param classed within a class
     * @param teams of three against three
     */
    public record WeeklyMatches(
            @DefaultValue("70") @PositiveOrZero int total,
            @DefaultValue("60") @PositiveOrZero int nonClassed,
            @DefaultValue("30") @PositiveOrZero int classed,
            @DefaultValue("10") @PositiveOrZero int teams) {}

    /**
     * What the winner of a match gets, an item and its amount.
     *
     * @param classed within a class
     * @param nonClassed between classes
     * @param teams each of the three
     */
    public record Rewards(
            @DefaultValue("13722x50") List<ItemAmount> classed,
            @DefaultValue("13722x40") List<ItemAmount> nonClassed,
            @DefaultValue("13722x85") List<ItemAmount> teams) {}

    /**
     * What a noble gets for a period, by the place among those of the same class.
     *
     * @param item its id
     * @param minMatches who fought fewer gets nothing
     * @param perPoint so many of the item
     * @param hero points of a hero on top
     * @param rank1 points of the best percent
     * @param rank2 points up to a tenth
     * @param rank3 points up to a quarter
     * @param rank4 points up to a half
     * @param rank5 points of the others
     */
    public record Passes(
            @DefaultValue("13722") @Positive int item,
            @DefaultValue("15") @PositiveOrZero int minMatches,
            @DefaultValue("1000") @PositiveOrZero int perPoint,
            @DefaultValue("200") @PositiveOrZero int hero,
            @DefaultValue("100") @PositiveOrZero int rank1,
            @DefaultValue("75") @PositiveOrZero int rank2,
            @DefaultValue("55") @PositiveOrZero int rank3,
            @DefaultValue("40") @PositiveOrZero int rank4,
            @DefaultValue("30") @PositiveOrZero int rank5) {}
}
