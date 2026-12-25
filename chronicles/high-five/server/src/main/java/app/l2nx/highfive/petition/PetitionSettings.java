/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What players write to the game masters.
 *
 * @param enabled whether a player can send any
 * @param perDay of one player
 * @param waiting of all players; while so many wait nobody can send another
 */
@Validated
@ConfigurationProperties("l2nx.petition")
public record PetitionSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("5") @PositiveOrZero int perDay,
        @DefaultValue("25") @PositiveOrZero int waiting) {}
