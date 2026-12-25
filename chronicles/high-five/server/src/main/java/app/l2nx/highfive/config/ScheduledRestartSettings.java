/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A restart by the clock of the server.
 *
 * @param enabled whether there is one
 * @param announced whether a player is told the next one when they enter
 * @param countdown players see it before the restart
 * @param times of the day, in quotes: {@code "08:00, 20:00"}
 * @param days empty for every day
 */
@Validated
@ConfigurationProperties("l2nx.game.restart.scheduled")
public record ScheduledRestartSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("false") boolean announced,
        @DefaultValue("10m") @NotNull @DurationMin Duration countdown,
        @DefaultValue("08:00") @NotEmpty List<LocalTime> times,
        @DefaultValue("wednesday") Set<DayOfWeek> days) {}
