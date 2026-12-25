/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import java.util.Set;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Who gets what a monster leaves. */
@Validated
@ConfigurationProperties("l2nx.loot")
public record LootSettings(
        @DefaultValue Auto auto, @DefaultValue RaidRights raidRights) {
    /**
     * What goes into the bag by itself instead of onto the ground.
     *
     * @param monsters what monsters leave
     * @param raids what raid bosses leave
     * @param herbs of any of them
     * @param items ids of those that always do
     * @param stopsWhenFull whether what a full bag has no room for is laid on the ground, or put in above the limit
     */
    public record Auto(
            @DefaultValue("false") boolean monsters,
            @DefaultValue("false") boolean raids,
            @DefaultValue("false") boolean herbs,
            @DefaultValue Set<@Positive Integer> items,
            @DefaultValue("true") boolean stopsWhenFull) {}

    /**
     * The command channel that was the first to attack a raid boss has its loot for itself.
     *
     * @param lasts after its last attack
     * @param channelSize players it needs at least
     */
    public record RaidRights(
            @DefaultValue("15m") @NotNull @DurationMin Duration lasts,
            @DefaultValue("45") @PositiveOrZero int channelSize) {}
}
