/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a player loses against a monster of the upper levels that is above its own level. Each list is by the gap of
 * levels, and its last number holds for every larger gap. Raid bosses and their minions are left out.
 *
 * @param damageFromLevel of the monster on; 99 for no such rule
 * @param damage of a blow, 0.7 for 70 percent
 * @param criticalDamage of a critical blow
 * @param skillDamage of a skill, also of a spell
 * @param resistanceFromLevel of the monster on; 99 for no such rule
 * @param resistance so many times as often a spell fails, from a gap of 3 levels on
 */
@Validated
@ConfigurationProperties("l2nx.combat.higher-monsters")
public record HigherMonsterSettings(
        @DefaultValue("78") @PositiveOrZero int damageFromLevel,

        @DefaultValue({"0.7", "0.6", "0.6", "0.55"}) @NotEmpty
        List<@PositiveOrZero Double> damage,

        @DefaultValue({"0.75", "0.65", "0.6", "0.58"}) @NotEmpty
        List<@PositiveOrZero Double> criticalDamage,

        @DefaultValue({"0.8", "0.7", "0.65", "0.62"}) @NotEmpty
        List<@PositiveOrZero Double> skillDamage,

        @DefaultValue("78") @PositiveOrZero int resistanceFromLevel,

        @DefaultValue({"2.5", "3.0", "3.25", "3.5"}) @NotEmpty
        List<@Positive Double> resistance) {}
