/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Where a player comes back to.
 *
 * @param anywhereInTown at one of the points of the town by chance, not always at the first
 * @param restored what a player rises with after a death, unless more is left
 */
@Validated
@ConfigurationProperties("l2nx.respawn")
public record RespawnSettings(
        @DefaultValue("true") boolean anywhereInTown,
        @DefaultValue Restored restored) {
    /**
     * In percent of the most it can have, 0 for nothing.
     *
     * @param cp combat points
     * @param hp the same share a door has when a game master raises it
     * @param mp mana
     */
    public record Restored(
            @DefaultValue("0") @Min(0) @Max(100) double cp,
            @DefaultValue("65") @Min(0) @Max(100) double hp,
            @DefaultValue("0") @Min(0) @Max(100) double mp) {}
}
