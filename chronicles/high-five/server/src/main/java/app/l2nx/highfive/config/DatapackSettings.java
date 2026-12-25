/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The data files of the game.
 *
 * @param folder the one that holds {@code data}
 * @param parseInParallel a shorter start for more load on the processor
 */
@Validated
@ConfigurationProperties("l2nx.game.datapack")
public record DatapackSettings(
        @DefaultValue(".") @NotBlank String folder,
        @DefaultValue("false") boolean parseInParallel) {}
