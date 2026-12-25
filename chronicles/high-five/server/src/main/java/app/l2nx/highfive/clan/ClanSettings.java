/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Clans and what they wait for.
 *
 * @param joinAfter for who has left a clan or was expelled, and for a clan that has expelled until it takes somebody in;
 *     the client says a day
 * @param createAfter for who has led a clan that is dissolved; the client says 10 days
 * @param dissolvedAfter from the request of the leader on, who can take it back until then
 * @param dissolutionAgainAfter from one request of the leader until the next one, also when the first was taken back; the
 *     client says seven days
 * @param membersForWar in each of the two clans at least; the client says 15
 * @param warAgainAfter from the end of a war until either of the two clans can declare one on the other; the client says
 *     5 days
 * @param newLeaderAtOnce whether a new leader takes over when named, or with the daily reset of Wednesday
 * @param membersTakeFromWarehouse whether others than the leader may, if they have the right to use the warehouse
 * @param takesCircletsBack whether the circlet of a castle goes when the clan loses the castle or the player leaves the clan
 * @param reputation what earns and costs a clan its reputation
 */
@Validated
@ConfigurationProperties("l2nx.clan")
public record ClanSettings(
        @DefaultValue("1d") @NotNull @DurationMin Duration joinAfter,
        @DefaultValue("10d") @NotNull @DurationMin Duration createAfter,
        @DefaultValue("7d") @NotNull @DurationMin Duration dissolvedAfter,
        @DefaultValue("7d") @NotNull @DurationMin Duration dissolutionAgainAfter,
        @DefaultValue("15") @PositiveOrZero int membersForWar,
        @DefaultValue("5d") @NotNull @DurationMin Duration warAgainAfter,
        @DefaultValue("false") boolean newLeaderAtOnce,
        @DefaultValue("false") boolean membersTakeFromWarehouse,
        @DefaultValue("true") boolean takesCircletsBack,
        @DefaultValue Alliance alliance,
        @DefaultValue Reputation reputation) {
    /**
     * Alliances of clans. The client says a day for each of the waits.
     *
     * @param clans at most, with the one that leads it
     * @param joinAfterLeaving for a clan that has left one
     * @param joinAfterExpulsion for a clan that was expelled from one
     * @param acceptAfterExpelling for the alliance that has expelled a clan, until it takes another one in
     * @param createAfterDissolving for the clan that has led one
     */
    public record Alliance(
            @DefaultValue("3") @Positive int clans,
            @DefaultValue("1d") @NotNull @DurationMin Duration joinAfterLeaving,
            @DefaultValue("1d") @NotNull @DurationMin Duration joinAfterExpulsion,
            @DefaultValue("1d") @NotNull @DurationMin Duration acceptAfterExpelling,
            @DefaultValue("1d") @NotNull @DurationMin Duration createAfterDissolving) {}

    /**
     * Points of reputation, which a clan has from level 5 on. The village masters tell their players most of these numbers.
     *
     * @param castleTaken in a siege; from another clan no more than that one had
     * @param castleLost in a siege
     * @param castleDefended in a siege
     * @param fortressTaken in a siege
     * @param fortressLost in a siege
     * @param ballista for each one destroyed in a fortress
     * @param kill in a war, taken from the other clan
     * @param hero for each member who becomes one
     * @param festivalWon for each member of the party with the highest score in the Festival of Darkness
     * @param academy for a member of the academy with a second class
     * @param bloodAlliance for one of them
     * @param tenBloodOaths for ten of them
     * @param hundredEpaulettes for a hundred Knight's Epaulettes
     * @param royalGuard what the clan pays for one
     * @param orderOfKnights what the clan pays for one
     * @param orderReinforced what the clan pays for 25 members in an order instead of 10
     */
    public record Reputation(
            @DefaultValue("1500") @PositiveOrZero int castleTaken,
            @DefaultValue("3000") @PositiveOrZero int castleLost,
            @DefaultValue("750") @PositiveOrZero int castleDefended,
            @DefaultValue("200") @PositiveOrZero int fortressTaken,
            @DefaultValue("0") @PositiveOrZero int fortressLost,
            @DefaultValue("30") @PositiveOrZero int ballista,
            @DefaultValue("1") @PositiveOrZero int kill,
            @DefaultValue("1000") @PositiveOrZero int hero,
            @DefaultValue("200") @PositiveOrZero int festivalWon,
            @DefaultValue Academy academy,
            @DefaultValue("500") @PositiveOrZero int bloodAlliance,
            @DefaultValue("200") @PositiveOrZero int tenBloodOaths,
            @DefaultValue("20") @PositiveOrZero int hundredEpaulettes,
            @DefaultValue("5000") @PositiveOrZero int royalGuard,
            @DefaultValue("10000") @PositiveOrZero int orderOfKnights,
            @DefaultValue("5000") @PositiveOrZero int orderReinforced) {}

    /**
     * The earlier a member has joined the academy, the more it brings.
     *
     * @param most who joined at level 16 or below
     * @param least who joined at level 39
     */
    public record Academy(
            @DefaultValue("650") @PositiveOrZero int most,
            @DefaultValue("190") @PositiveOrZero int least) {
        private static final int EARLIEST = 16;
        private static final int LATEST = 39;

        /** Falls evenly from one to the other. */
        public int forJoiningAt(int level) {
            final int late = Math.clamp(level, EARLIEST, LATEST) - EARLIEST;
            return most - ((late * (most - least)) / (LATEST - EARLIEST));
        }
    }
}
