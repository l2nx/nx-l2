/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param cpu of the whole machine
 * @param memory of this process
 * @param waitForEvents no restart during a siege, nor while a player fights a raid boss, in the Olympiad, at an event or
 *     in an instance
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
        @DefaultValue("1m") @NotNull Duration interval) {}
