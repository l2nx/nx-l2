/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Factors for single classes of players. Each setting takes a line for each class, such as {@code archmage: 1.1}; a class
 * that is not named has 1. The servitors and pets of a player count for its class.
 *
 * @param pvp against players, their servitors and their pets; here {@code physical-skill.defence} counts against blows
 *     without a skill too, on top of {@code attack.defence}
 * @param pve against monsters; here {@code magic.defence} and {@code physical-skill.defence} are what the class makes of the
 *     magic defence of a monster that it hits with a skill
 * @param healing how much a skill of the class heals, unless it takes an item
 * @param skillMastery the chance of a skill mastery
 * @param reuse the time until a skill can be cast again
 * @param xp experience for a kill
 * @param sp skill points for a kill
 */
@Validated
@ConfigurationProperties("l2nx.class-balance")
public record ClassBalanceSettings(
        @DefaultValue Hits pvp,
        @DefaultValue Hits pve,
        @DefaultValue Map<PlayerClass, @PositiveOrZero Float> healing,
        @DefaultValue Map<PlayerClass, @PositiveOrZero Float> skillMastery,
        @DefaultValue Map<PlayerClass, @PositiveOrZero Float> reuse,
        @DefaultValue Map<PlayerClass, @PositiveOrZero Float> xp,
        @DefaultValue Map<PlayerClass, @PositiveOrZero Float> sp) {
    public ClassBalanceSettings {
        healing = byClass(healing);
        skillMastery = byClass(skillMastery);
        reuse = byClass(reuse);
        xp = byClass(xp);
        sp = byClass(sp);
    }

    /**
     * @param magic spells
     * @param physicalSkill other skills
     * @param attack blows without a skill
     * @param blow skills for a dagger, such as Backstab
     * @param energy skills that spend Force
     */
    public record Hits(
            @DefaultValue Factors magic,
            @DefaultValue Factors physicalSkill,
            @DefaultValue Factors attack,
            @DefaultValue FewFactors blow,
            @DefaultValue FewFactors energy) {}

    /**
     * @param damage the class does
     * @param defence of the class against it
     * @param criticalChance how often a hit of the class is critical
     * @param criticalDamage the class does with a critical hit
     */
    public record Factors(
            @DefaultValue Map<PlayerClass, @PositiveOrZero Float> damage,
            @DefaultValue Map<PlayerClass, @PositiveOrZero Float> defence,
            @DefaultValue Map<PlayerClass, @PositiveOrZero Float> criticalChance,
            @DefaultValue Map<PlayerClass, @PositiveOrZero Float> criticalDamage) {
        public Factors {
            damage = byClass(damage);
            defence = byClass(defence);
            criticalChance = byClass(criticalChance);
            criticalDamage = byClass(criticalDamage);
        }
    }

    /**
     * @param damage the class does
     * @param defence of the class against it
     */
    public record FewFactors(
            @DefaultValue Map<PlayerClass, @PositiveOrZero Float> damage,
            @DefaultValue Map<PlayerClass, @PositiveOrZero Float> defence) {
        public FewFactors {
            damage = byClass(damage);
            defence = byClass(defence);
        }
    }

    /** Asked with each hit. */
    private static Map<PlayerClass, Float> byClass(Map<PlayerClass, Float> factors) {
        final Map<PlayerClass, Float> byClass = new EnumMap<>(PlayerClass.class);
        byClass.putAll(factors);
        return Collections.unmodifiableMap(byClass);
    }

    public static float factorOf(Map<PlayerClass, Float> factors, PlayerClass playerClass) {
        final Float factor = factors.get(playerClass);
        return factor == null ? 1 : factor;
    }
}
