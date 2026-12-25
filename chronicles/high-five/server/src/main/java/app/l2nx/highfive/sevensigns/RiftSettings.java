/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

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
 * The Dimensional Rift: a party goes through rooms full of monsters.
 *
 * @param minParty players a party needs at least, also to stay
 * @param jumps to other rooms, of which the party may choose one itself
 * @param monstersAfter so long after the party has come into a room
 * @param shortestStay in a room, in whole seconds; the stay is by chance between the two
 * @param longestStay in a room, in whole seconds
 * @param stayWithBoss so many times longer in the room of the boss
 * @param cost Dimension Fragments that each member pays
 */
@Validated
@ConfigurationProperties("l2nx.rift")
public record RiftSettings(
        @DefaultValue("2") @Positive int minParty,
        @DefaultValue("4") @Range(min = 1, max = 8) int jumps,
        @DefaultValue("10s") @NotNull @DurationMin Duration monstersAfter,
        @DefaultValue("8m") @NotNull @DurationMin Duration shortestStay,
        @DefaultValue("10m") @NotNull @DurationMin Duration longestStay,
        @DefaultValue("1.5") @Positive double stayWithBoss,
        @DefaultValue Cost cost) {
    /**
     * By the area, from the easiest one to the hardest.
     *
     * @param recruit for the area of recruits
     * @param soldier for the area of soldiers
     * @param officer for the area of officers
     * @param captain for the area of captains
     * @param commander for the area of commanders
     * @param hero for the area of heroes
     */
    public record Cost(
            @DefaultValue("18") @PositiveOrZero int recruit,
            @DefaultValue("21") @PositiveOrZero int soldier,
            @DefaultValue("24") @PositiveOrZero int officer,
            @DefaultValue("27") @PositiveOrZero int captain,
            @DefaultValue("30") @PositiveOrZero int commander,
            @DefaultValue("33") @PositiveOrZero int hero) {}
}
