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

/**
 * Raid bosses, and the grand bosses one by one: when each of them comes back and what it asks of who enters.
 *
 * @param strength in percent of what their data say
 * @param respawn of those that are no grand bosses
 * @param patience of a boss and its minions with who fights them
 */
@Validated
@ConfigurationProperties("l2nx.raid-boss")
public record RaidBossSettings(
        @DefaultValue Strength strength,
        @DefaultValue Respawn respawn,
        @DefaultValue Patience patience,
        @DefaultValue Antharas antharas,
        @DefaultValue Valakas valakas,
        @DefaultValue Baium baium,
        @DefaultValue Core core,
        @DefaultValue Orfen orfen,
        @DefaultValue QueenAnt queenAnt,
        @DefaultValue Beleth beleth) {
    /**
     * In percent of what the data of a raid boss say, 110 for a tenth more. Its minions and the grand bosses have it too.
     *
     * @param hpRegeneration how fast its HP come back
     * @param mpRegeneration how fast its MP come back
     * @param physicalDefence against blows
     * @param magicDefence against spells
     * @param physicalAttack of its blows
     * @param magicAttack of its spells
     */
    public record Strength(
            @DefaultValue("100") @PositiveOrZero double hpRegeneration,
            @DefaultValue("100") @PositiveOrZero double mpRegeneration,
            @DefaultValue("100") @PositiveOrZero double physicalDefence,
            @DefaultValue("100") @PositiveOrZero double magicDefence,
            @DefaultValue("100") @PositiveOrZero double physicalAttack,
            @DefaultValue("100") @PositiveOrZero double magicAttack) {}

    /**
     * A raid boss comes back at a time by chance between two that its data say.
     *
     * @param shortest so many times the earlier one
     * @param longest so many times the later one
     */
    public record Respawn(
            @DefaultValue("1") @PositiveOrZero double shortest,
            @DefaultValue("1") @PositiveOrZero double longest) {}

    /**
     * For so many turns in a row one of them keeps to its target. After that it may take another one at every turn, the
     * likelier the less life it has.
     *
     * @param raidBoss turns of a raid boss
     * @param grandBoss turns of a grand boss
     * @param minion turns of a minion of either
     */
    public record Patience(
            @DefaultValue("30") @PositiveOrZero int raidBoss,
            @DefaultValue("30") @PositiveOrZero int grandBoss,
            @DefaultValue("30") @PositiveOrZero int minion) {}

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
