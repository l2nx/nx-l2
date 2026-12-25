/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fame;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Fame of a player.
 *
 * @param enabled whether a siege gives any
 * @param most a player can have; what is more is lost
 * @param forTheDead whether who lies dead in the zone of a siege gets it too
 * @param castle at the siege of a castle and in a territory war
 * @param fortress at the battle for a fortress
 */
@Validated
@ConfigurationProperties("l2nx.fame")
public record FameSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("100000") @PositiveOrZero int most,
        @DefaultValue("true") boolean forTheDead,
        @DefaultValue Castle castle,
        @DefaultValue Fortress fortress) {
    /**
     * At the siege of a castle and in a territory war.
     *
     * @param interval between two times
     * @param amount each time
     */
    public record Castle(
            @DefaultValue("5m") @NotNull @DurationMin(seconds = 1)
            Duration interval,

            @DefaultValue("125") @PositiveOrZero int amount) {}

    /**
     * At the battle for a fortress.
     *
     * @param interval between two times
     * @param amount each time
     */
    public record Fortress(
            @DefaultValue("5m") @NotNull @DurationMin(seconds = 1)
            Duration interval,

            @DefaultValue("31") @PositiveOrZero int amount) {}
}
