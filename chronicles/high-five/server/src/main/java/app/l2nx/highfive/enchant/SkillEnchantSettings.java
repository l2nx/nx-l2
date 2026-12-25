/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Enchanting skills.
 *
 * @param cost so many times the SP and Adena of the data
 * @param safeCost the same for a safe enchantment, which leaves the level when it fails
 * @param needsBook whether it costs the book of the skill; a safe enchantment always does
 */
@Validated
@ConfigurationProperties("l2nx.skill.enchant")
public record SkillEnchantSettings(
        @DefaultValue("1") @PositiveOrZero int cost,
        @DefaultValue("5") @PositiveOrZero int safeCost,
        @DefaultValue("true") boolean needsBook) {}
