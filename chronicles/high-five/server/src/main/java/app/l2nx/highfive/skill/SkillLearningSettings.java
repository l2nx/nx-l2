/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How a player comes to its skills.
 *
 * @param byItself whether a player knows every skill of its class as soon as it has the level, without a trainer
 * @param withoutItems of those learnt by itself, also the ones a trainer asks an item for
 * @param forgottenScrolls of those learnt by itself, also the ones of the Forgotten Scrolls
 * @param divineInspiration whether Divine Inspiration is learnt by itself
 * @param divineInspirationNeedsBook whether a trainer asks for the book of Divine Inspiration
 * @param clanNeedsItems whether the skills of a clan cost items, as Life Crystals
 * @param anyClass whether trainers teach the skills of every class; those of another one cost twice the skill points,
 *     and three times between a fighter and a mage
 * @param transformationsWithoutQuest whether transformations are taught without the quest
 * @param certificateReset adena for taking back the skills of the certificates of a subclass
 * @param transferReset adena for taking back the skills healers have transferred
 * @param lostWithTheLevel whether a player who has lost levels also loses the levels of skills it is too low for
 */
@Validated
@ConfigurationProperties("l2nx.skill.learning")
public record SkillLearningSettings(
        @DefaultValue("false") boolean byItself,
        @DefaultValue("false") boolean withoutItems,
        @DefaultValue("false") boolean forgottenScrolls,
        @DefaultValue("false") boolean divineInspiration,
        @DefaultValue("true") boolean divineInspirationNeedsBook,
        @DefaultValue("true") boolean clanNeedsItems,
        @DefaultValue("false") boolean anyClass,
        @DefaultValue("false") boolean transformationsWithoutQuest,
        @DefaultValue("10000000") @PositiveOrZero long certificateReset,
        @DefaultValue("10000000") @PositiveOrZero long transferReset,
        @DefaultValue("true") boolean lostWithTheLevel) {}
