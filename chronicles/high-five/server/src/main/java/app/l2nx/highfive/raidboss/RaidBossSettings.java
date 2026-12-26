/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.hibernate.validator.constraints.time.DurationMax;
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
 * @param announcements that everybody in the game reads
 * @param ranking what the players with the most points of the week bring their clans
 */
@Validated
@ConfigurationProperties("l2nx.raid-boss")
public record RaidBossSettings(
        @DefaultValue Strength strength,
        @DefaultValue Respawn respawn,
        @DefaultValue Patience patience,
        @DefaultValue Announcements announcements,
        @DefaultValue Ranking ranking,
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
     * @param raidBoss of the raid bosses that are no grand bosses
     * @param grandBoss of the grand bosses
     * @param silentSpawns ids of those of either kind whose coming is never announced
     * @param silentDeaths ids of those of either kind whose death is never announced
     */
    public record Announcements(
            @DefaultValue Announced raidBoss,
            @DefaultValue Announced grandBoss,
            @DefaultValue Set<Integer> silentSpawns,
            @DefaultValue Set<Integer> silentDeaths) {
        public boolean tellOfSpawn(int bossId, boolean grand, boolean inInstance) {
            final Announced kind = kindOf(grand);
            return kind.spawn() && (!inInstance || kind.inInstances()) && !silentSpawns.contains(bossId);
        }

        public boolean tellOfDeath(int bossId, boolean grand, boolean inInstance) {
            final Announced kind = kindOf(grand);
            return kind.death() && (!inInstance || kind.inInstances()) && !silentDeaths.contains(bossId);
        }

        private Announced kindOf(boolean grand) {
            return grand ? grandBoss : raidBoss;
        }
    }

    /**
     * @param spawn that one has come
     * @param death that one is defeated
     * @param inInstances both also of those in an instance
     */
    public record Announced(
            @DefaultValue("false") boolean spawn,
            @DefaultValue("false") boolean death,
            @DefaultValue("false") boolean inInstances) {}

    /**
     * Points of reputation, given every Monday.
     *
     * @param topTen for the first place, the second and so on, ten numbers
     * @param topFifty for each place from the eleventh on
     * @param topHundred for each place from the fifty-first on
     */
    public record Ranking(
            @DefaultValue({"1250", "900", "700", "600", "450", "350", "300", "200", "150", "100"})
            @NotNull
            @Size(min = 10, max = 10)
            List<@PositiveOrZero Integer> topTen,

            @DefaultValue("25") @PositiveOrZero int topFifty,
            @DefaultValue("12") @PositiveOrZero int topHundred) {
        /** @param place from 1 to 100 */
        int reputationFor(int place) {
            if (place <= topTen.size()) {
                return topTen.get(place - 1);
            }
            return place <= 50 ? topFifty : topHundred;
        }
    }

    /**
     * @param gathering between the first one who enters and the boss, for the others to come in, a day at most
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     * @param greetsHeroes says something else when a hero is among those who came
     */
    public record Antharas(
            @DefaultValue("20m") @NotNull @DurationMin @DurationMax(days = 1)
            Duration gathering,

            @DefaultValue("120h") @NotNull @DurationMin Duration respawn,
            @DefaultValue("24h") @NotNull @DurationMin Duration respawnSpread,
            @DefaultValue("true") boolean greetsHeroes) {}

    /**
     * @param gathering between the first one who enters and the boss, for the others to come in, a day at most
     * @param respawn after its death
     * @param respawnSpread so much earlier or later at most, by chance
     * @param greetsHeroes says something else when a hero is among those who came
     */
    public record Valakas(
            @DefaultValue("30m") @NotNull @DurationMin @DurationMax(days = 1)
            Duration gathering,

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
