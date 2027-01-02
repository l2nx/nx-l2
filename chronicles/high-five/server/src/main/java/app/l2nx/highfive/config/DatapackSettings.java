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
 * @param checksPages whether the log names dialogs that hold other letters than those of ASCII
 * @param custom the folders named {@code custom}, for changes that an update of ours does not touch
 */
@Validated
@ConfigurationProperties("l2nx.game.datapack")
public record DatapackSettings(
        @DefaultValue(".") @NotBlank String folder,
        @DefaultValue("false") boolean parseInParallel,
        @DefaultValue("true") boolean checksPages,
        @DefaultValue Custom custom) {
    /**
     * @param npcs whether {@code data/stats/npcs/custom} is read; without them no player events, weddings or borrowed looks
     * @param skills whether {@code data/stats/skills/custom} is read
     * @param items whether {@code data/stats/items/custom} is read
     * @param exchanges whether {@code data/multisell/custom} is read
     * @param shops whether {@code data/buylists/custom} is read
     */
    public record Custom(
            @DefaultValue("true") boolean npcs,
            @DefaultValue("true") boolean skills,
            @DefaultValue("true") boolean items,
            @DefaultValue("true") boolean exchanges,
            @DefaultValue("true") boolean shops) {}
}
