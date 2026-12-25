/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** The grand bosses: when each of them comes back and what it asks of who enters. */
@Validated
@ConfigurationProperties("l2nx.raid-boss")
public record RaidBossSettings(
        @DefaultValue Antharas antharas,
        @DefaultValue Valakas valakas,
        @DefaultValue Baium baium,
        @DefaultValue Core core,
        @DefaultValue Orfen orfen,
        @DefaultValue QueenAnt queenAnt,
        @DefaultValue Beleth beleth) {
    /**
     * @param gathering between the first one who enters and the boss, for the others to come in
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     * @param greetsHeroes says something else when a hero is among those who came
     */
    public record Antharas(
            @DefaultValue("20m") @NotNull @DurationMin Duration gathering,
            @DefaultValue("120h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("24h") @NotNull @DurationMin Duration respawnSpread,
            @DefaultValue("true") boolean greetsHeroes) {}

    /**
     * @param gathering between the first one who enters and the boss, for the others to come in
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     * @param greetsHeroes says something else when a hero is among those who came
     */
    public record Valakas(
            @DefaultValue("30m") @NotNull @DurationMin Duration gathering,
            @DefaultValue("120h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("24h") @NotNull @DurationMin Duration respawnSpread,
            @DefaultValue("true") boolean greetsHeroes) {}

    /**
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     * @param greetsHeroes says something else when a hero is among those who came
     */
    public record Baium(
            @DefaultValue("120h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("3h") @NotNull @DurationMin Duration respawnSpread,
            @DefaultValue("true") boolean greetsHeroes) {}

    /**
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     */
    public record Core(
            @DefaultValue("30h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("2h") @NotNull @DurationMin Duration respawnSpread) {}

    /**
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     */
    public record Orfen(
            @DefaultValue("48h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("2h") @NotNull @DurationMin Duration respawnSpread) {}

    /**
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     */
    public record QueenAnt(
            @DefaultValue("24h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("2h") @NotNull @DurationMin Duration respawnSpread) {}

    /**
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     * @param minPlayers of the command channel that wants to enter
     */
    public record Beleth(
            @DefaultValue("120h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("24h") @NotNull @DurationMin Duration respawnSpread,
            @DefaultValue("36") @PositiveOrZero int minPlayers) {}
}
