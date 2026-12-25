/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Handy's Block Checker on Fantasy Isle.
 *
 * @param enabled whether it is played; read at the start
 * @param minTeam players each side needs at least
 * @param fair whether players are moved until both sides have the same number
 */
@Validated
@ConfigurationProperties("l2nx.block-checker")
public record BlockCheckerSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("2") @Positive int minTeam,
        @DefaultValue("true") boolean fair) {}
