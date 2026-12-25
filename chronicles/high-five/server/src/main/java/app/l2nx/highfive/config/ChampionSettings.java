/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.ItemAmount;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.hibernate.validator.constraints.Range;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Some monsters come into the world as champions, stronger and worth more. Never raid bosses, their minions or monsters of
 * a quest.
 *
 * @param enabled whether there are any
 * @param chance of a monster to be one when it comes into the world, in percent
 * @param minLevel of a monster that may be one
 * @param maxLevel of a monster that may be one
 * @param inInstances whether also in instances
 * @param passive whether they attack nobody first
 * @param title above their heads
 * @param aura whether they glow red
 * @param strength so many times what the monster has otherwise
 * @param rewards for their death
 */
@Validated
@ConfigurationProperties("l2nx.monster.champions")
public record ChampionSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("5") @Range(max = 100) int chance,
        @DefaultValue("20") @PositiveOrZero int minLevel,
        @DefaultValue("70") @PositiveOrZero int maxLevel,
        @DefaultValue("false") boolean inInstances,
        @DefaultValue("false") boolean passive,
        @DefaultValue("Champion") @NotBlank String title,
        @DefaultValue("true") boolean aura,
        @DefaultValue Strength strength,
        @DefaultValue Rewards rewards) {
    /**
     * @param hp how much it withstands
     * @param hpRegeneration how fast its HP come back
     * @param attack of its blows and spells
     * @param attackSpeed of its blows and spells
     */
    public record Strength(
            @DefaultValue("8") @Positive int hp,
            @DefaultValue("1") @PositiveOrZero float hpRegeneration,
            @DefaultValue("1") @PositiveOrZero float attack,
            @DefaultValue("1") @PositiveOrZero float attackSpeed) {}

    /**
     * The first five are so many times what the monster gives otherwise.
     *
     * @param experience and skill points
     * @param dropChance of everything but adena
     * @param dropAmount of everything but adena
     * @param adenaChance of adena, in a quest of Ancient Adena too
     * @param adenaAmount of adena, in a quest of Ancient Adena too
     * @param items given besides, {@code 6393x1} for one of item 6393
     * @param itemsFromLower how often a champion below the level of its killer gives these items, in percent
     * @param itemsFromHigher how often any other one gives them, in percent
     * @param vitality whether the vitality of the killer counts too; that multiplies the experience once more
     */
    public record Rewards(
            @DefaultValue("8") @PositiveOrZero float experience,
            @DefaultValue("8") @PositiveOrZero float dropChance,
            @DefaultValue("1") @PositiveOrZero float dropAmount,
            @DefaultValue("1") @PositiveOrZero float adenaChance,
            @DefaultValue("1") @PositiveOrZero float adenaAmount,
            @DefaultValue("6393x1") List<ItemAmount> items,
            @DefaultValue("0") @Range(max = 100) int itemsFromLower,
            @DefaultValue("100") @Range(max = 100) int itemsFromHigher,
            @DefaultValue("false") boolean vitality) {
        public List<ItemHolder> asHolders() {
            return items.stream()
                    .map(item -> new ItemHolder(item.itemId(), item.amount()))
                    .toList();
        }
    }
}
