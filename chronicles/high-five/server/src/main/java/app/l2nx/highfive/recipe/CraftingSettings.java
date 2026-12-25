/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Making things by recipes.
 *
 * @param enabled whether players can
 * @param inCombat whether they can while they fight
 * @param masterwork whether something rare can come out instead; more of the same always can
 * @param masterworkChance so many times the chance of the recipe
 * @param dwarvenRecipes the most a dwarf knows; skills add to them
 * @param commonRecipes the most common ones a player knows; skills add to them
 * @param offersKept whether a workshop still knows its offers after a logout
 */
@Validated
@ConfigurationProperties("l2nx.crafting")
public record CraftingSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("false") boolean inCombat,
        @DefaultValue("true") boolean masterwork,
        @DefaultValue("1") @PositiveOrZero double masterworkChance,
        @DefaultValue("50") @PositiveOrZero int dwarvenRecipes,
        @DefaultValue("50") @PositiveOrZero int commonRecipes,
        @DefaultValue("false") boolean offersKept) {}
