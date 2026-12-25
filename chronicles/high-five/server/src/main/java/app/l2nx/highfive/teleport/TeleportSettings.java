/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Whoever is moved from one place to another at once.
 *
 * @param spread at most so far from the place, by chance, 0 for exactly there
 * @param freeUpToLevel the gatekeepers take nothing
 * @param duringSieges whether the gatekeepers send to a town, or from one, whose castle is under siege
 * @param loadLimit the time a client has to load the place, 0 for no limit; after it the player stands there without the
 *     word of its client, and until then nobody sees or attacks it
 * @param escapeAfter the command {@code /unstuck}
 * @param bookmarkItem the id of the item that saving a place costs, 0 for none
 */
@Validated
@ConfigurationProperties("l2nx.teleport")
public record TeleportSettings(
        @DefaultValue("50") @PositiveOrZero int spread,
        @DefaultValue("40") @PositiveOrZero int freeUpToLevel,
        @DefaultValue("false") boolean duringSieges,
        @DefaultValue("2m") @NotNull @DurationMin Duration loadLimit,
        @DefaultValue("5m") @NotNull @DurationMin Duration escapeAfter,
        @DefaultValue Protection protection,
        @DefaultValue("20033") @PositiveOrZero int bookmarkItem) {
    /**
     * Until the player does something, at most so long, 0 for none.
     *
     * @param afterEntry into the game: monsters leave the player alone, and nothing hurts its summon
     * @param afterTeleport nothing hurts the player
     */
    public record Protection(
            @DefaultValue("10m") @NotNull @DurationMin Duration afterEntry,
            @DefaultValue("0s") @NotNull @DurationMin Duration afterTeleport) {}
}
