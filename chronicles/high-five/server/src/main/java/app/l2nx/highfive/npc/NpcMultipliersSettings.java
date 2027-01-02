/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npc;

import jakarta.validation.constraints.PositiveOrZero;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How many times stronger kinds of NPCs are than their data say. Taken when the data of the NPCs are read.
 *
 * @param monster every ordinary monster
 * @param raidBoss raid bosses and grand bosses, on top of {@code l2nx.raid-boss.strength}
 * @param guard the guards of towns
 * @param defender the guards of a castle or a fortress
 */
@Validated
@ConfigurationProperties("l2nx.npc.multipliers")
public record NpcMultipliersSettings(
        @DefaultValue Stats monster,
        @DefaultValue Stats raidBoss,
        @DefaultValue Stats guard,
        @DefaultValue Stats defender) {
    /**
     * @param hp the most it can have
     * @param mp the most it can have
     * @param physicalAttack of its blows
     * @param magicAttack of its spells
     * @param physicalDefence against blows
     * @param magicDefence against spells
     * @param aggroRange how far it sees whom it attacks
     * @param helpRange how far its kind hears it call for help
     */
    public record Stats(
            @DefaultValue("1") @PositiveOrZero double hp,
            @DefaultValue("1") @PositiveOrZero double mp,
            @DefaultValue("1") @PositiveOrZero double physicalAttack,
            @DefaultValue("1") @PositiveOrZero double magicAttack,
            @DefaultValue("1") @PositiveOrZero double physicalDefence,
            @DefaultValue("1") @PositiveOrZero double magicDefence,
            @DefaultValue("1") @PositiveOrZero double aggroRange,
            @DefaultValue("1") @PositiveOrZero double helpRange) {}

    /**
     * @param type of the data of the NPCs
     * @return {@code null} for a kind without multipliers
     */
    public @Nullable Stats of(String type) {
        return switch (type) {
            case "Monster", "TerritoryStructure" -> monster;
            case "RaidBoss", "GrandBoss" -> raidBoss;
            case "Guard" -> guard;
            case "Defender" -> defender;
            default -> null;
        };
    }
}
