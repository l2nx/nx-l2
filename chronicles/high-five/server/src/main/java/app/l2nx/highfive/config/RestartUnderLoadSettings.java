/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A restart in ten minutes when too much of the machine is in use.
 *
 * @param enabled whether there is one
 * @param cpu look at the processor of the whole machine
 * @param memory look at the memory of the server
 * @param waitForEvents no restart during a siege, nor while a player fights a raid boss, in the Olympiad, at an event
 *     or in an instance
 * @param percentage in use, above which the server restarts
 * @param interval between two looks
 */
@Validated
@ConfigurationProperties("l2nx.game.restart.under-load")
public record RestartUnderLoadSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("true") boolean cpu,
        @DefaultValue("false") boolean memory,
        @DefaultValue("true") boolean waitForEvents,
        @DefaultValue("95") @Min(1) @Max(100) int percentage,

        @DefaultValue("1m") @NotNull @DurationMin(seconds = 1)
        Duration interval) {}
