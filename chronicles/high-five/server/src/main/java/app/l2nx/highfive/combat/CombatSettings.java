/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How blows and spells are reckoned.
 *
 * @param hitInterrupts the drawing of a bow, the casting of a skill, or both
 * @param magicCanFail whether a spell does less, or nothing, to who resists it
 * @param magicSuccessBySkillLevel whether the level of the skill counts for that, where it has one, or that of its caster
 * @param shieldTakesFromDamage whether a shield takes its defence off the damage, or adds it to the defence
 * @param perfectBlock in percent, of the blows a shield can stop; such a blow does nothing
 * @param bowByDistance whether a bow does less from up close and more from afar
 * @param fallingHurts whether a deep fall takes HP
 * @param drowning whether players run out of breath under water
 * @param debuffsResisted whether what the target has against a debuff makes it shorter, down to half of its time, or it always
 *     lasts as long as the data of the skill say
 */
@Validated
@ConfigurationProperties("l2nx.combat")
public record CombatSettings(
        @DefaultValue("cast") @NotNull HitInterrupts hitInterrupts,
        @DefaultValue("true") boolean magicCanFail,
        @DefaultValue("true") boolean magicSuccessBySkillLevel,
        @DefaultValue("false") boolean shieldTakesFromDamage,
        @DefaultValue("10") @Min(0) @Max(100) int perfectBlock,
        @DefaultValue("false") boolean bowByDistance,
        @DefaultValue("true") boolean fallingHurts,
        @DefaultValue("true") boolean drowning,
        @DefaultValue("true") boolean debuffsResisted) {}
