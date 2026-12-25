/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A line in the middle of the screen for who enters the game.
 *
 * @param enabled whether there is one
 * @param text of it; # begins a new line, and there is room for two
 * @param lasts how long it stays
 */
@Validated
@ConfigurationProperties("l2nx.welcome-message")
public record WelcomeSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("Welcome to our server!") @NotBlank String text,
        @DefaultValue("10s") @NotNull @DurationMin Duration lasts) {}
