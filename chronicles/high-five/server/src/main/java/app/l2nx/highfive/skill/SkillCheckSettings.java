/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Whether the skills a character has learned are looked over when it enters the game or changes its class. What it may not
 * have goes to {@code audit.log}.
 *
 * @param enabled whether anything is looked over; who misses a Holy Pomander also gets it again then
 * @param takesAway whether a character loses a skill it may not have
 * @param gameMasters whether game masters are looked over too
 */
@Validated
@ConfigurationProperties("l2nx.skill.check")
public record SkillCheckSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("true") boolean takesAway,
        @DefaultValue("false") boolean gameMasters) {}
