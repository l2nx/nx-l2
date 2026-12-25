/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Elemental attributes of weapons and armor. What {@code //setconfig} has set holds until the server stops, whatever is
 * written here.
 *
 * @param chance that one is added
 */
@Validated
@ConfigurationProperties("l2nx.attribute")
public record AttributeSettings(@DefaultValue Chance chance) {
    /**
     * In percent, for one of each kind.
     *
     * @param stone also of a rough ore
     * @param crystal the next better kind
     * @param jewel better than a crystal
     * @param energy the best
     */
    public record Chance(
            @DefaultValue("50") @Min(0) @Max(100) double stone,
            @DefaultValue("30") @Min(0) @Max(100) double crystal,
            @DefaultValue("20") @Min(0) @Max(100) double jewel,
            @DefaultValue("10") @Min(0) @Max(100) double energy) {}
}
