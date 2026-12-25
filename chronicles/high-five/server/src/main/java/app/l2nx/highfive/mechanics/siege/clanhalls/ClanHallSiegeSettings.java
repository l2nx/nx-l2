/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The battle for a clan hall that is won and not bought.
 *
 * @param minClanLevel for a clan that wants to take part
 * @param maxAttackers clans that may register
 * @param flagsPerClan headquarters a clan may put up
 * @param fame for who stands in the battle
 */
@Validated
@ConfigurationProperties("l2nx.clan-hall-siege")
public record ClanHallSiegeSettings(
        @DefaultValue("4") @PositiveOrZero int minClanLevel,
        @DefaultValue("500") @PositiveOrZero int maxAttackers,
        @DefaultValue("1") @PositiveOrZero int flagsPerClan,
        @DefaultValue Fame fame) {
    /**
     * @param enabled whether there is any
     * @param amount each time
     * @param interval between two times, 0 for never
     */
    public record Fame(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("0") @PositiveOrZero int amount,
            @DefaultValue("0s") @NotNull @DurationMin Duration interval) {}
}
