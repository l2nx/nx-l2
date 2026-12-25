/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import java.time.Duration;
import java.util.Map;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Other times of single skills than their data say, by the id of the skill.
 *
 * @param durations {@code 264: 1h} for an hour of skill 264; enchanted for a longer time it lasts so much longer
 * @param cooldowns {@code 264: 10s} for ten seconds until it can be used again
 */
@Validated
@ConfigurationProperties("l2nx.skill.times")
public record SkillTimesSettings(
        @DefaultValue Map<Integer, @DurationMin Duration> durations,
        @DefaultValue Map<Integer, @DurationMin Duration> cooldowns) {}
