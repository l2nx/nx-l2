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
        @DefaultValue Alliance alliance) {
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
}
