/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What the statistics of a character come to.
 *
 * @param runSpeedBonus on top of the speed of every player, walking too
 * @param load players and pets carry so many times the weight
 * @param regeneration how fast HP, MP and CP come back
 * @param most the limits, whatever equipment and skills add
 */
@Validated
@ConfigurationProperties("l2nx.stat")
public record StatSettings(
        @DefaultValue("0") int runSpeedBonus,
        @DefaultValue("1") @Positive double load,
        @DefaultValue Regeneration regeneration,
        @DefaultValue Most most) {
    /**
     * In percent.
     *
     * @param hp of everyone but raid bosses, so of monsters too
     * @param mp the same
     * @param cp only players have them
     */
    public record Regeneration(
            @DefaultValue("100") @PositiveOrZero double hp,
            @DefaultValue("100") @PositiveOrZero double mp,
            @DefaultValue("100") @PositiveOrZero double cp) {}

    /**
     * For monsters too, but for the speeds of players. Game masters go beyond the running and the attack speed.
     *
     * @param runSpeed of a player, walking too
     * @param physicalAttack P. Atk.
     * @param magicAttack M. Atk.
     * @param physicalCritical critical rate, 10 is one percent
     * @param magicCritical critical rate of spells, 10 is one percent
     * @param attackSpeed of a player
     * @param castingSpeed of everyone
     * @param evasion of doors too
     */
    public record Most(
            @DefaultValue("250") @Positive int runSpeed,
            @DefaultValue("999999") @Positive int physicalAttack,
            @DefaultValue("999999") @Positive int magicAttack,
            @DefaultValue("500") @PositiveOrZero int physicalCritical,
            @DefaultValue("200") @PositiveOrZero int magicCritical,
            @DefaultValue("1500") @Positive int attackSpeed,
            @DefaultValue("1999") @Positive int castingSpeed,
            @DefaultValue("250") @PositiveOrZero int evasion) {}
}
