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

/** Who gets what a monster leaves, and what becomes of the things on the ground. */
@Validated
@ConfigurationProperties("l2nx.loot")
public record LootSettings(
        @DefaultValue Auto auto,
        @DefaultValue RaidRights raidRights,
        @DefaultValue Ground ground) {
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

    /**
     * What lies there. A lifetime of 0 is for ever.
     *
     * @param playersDrop whether players may lay something down; game masters always may
     * @param lifetime of what a monster leaves, and of what a death takes from a player where no more may lie
     * @param herbLifetime of herbs
     * @param laidDownLifetime of what players lay down, whether the server runs or not
     * @param lastingItems ids of those that never vanish
     * @param mostPerCharacter things that one character may leave in the world; it can lay nothing more down then, 0 for no
     *     limit
     * @param mostPerRegion things of players in a square of 2048; nobody can lay more down there then, 0 for no limit
     * @param monsterLootSaved whether what a monster leaves is there again after a restart, if it has lain for 30 seconds;
     *     what players lay down always is
     */
    public record Ground(
            @DefaultValue("true") boolean playersDrop,
            @DefaultValue("10m") @NotNull @DurationMin Duration lifetime,
            @DefaultValue("1m") @NotNull @DurationMin Duration herbLifetime,
            @DefaultValue("7d") @NotNull @DurationMin Duration laidDownLifetime,
            @DefaultValue Set<@Positive Integer> lastingItems,
            @DefaultValue("1000") @PositiveOrZero int mostPerCharacter,
            @DefaultValue("250") @PositiveOrZero int mostPerRegion,
            @DefaultValue("false") boolean monsterLootSaved) {}
}
