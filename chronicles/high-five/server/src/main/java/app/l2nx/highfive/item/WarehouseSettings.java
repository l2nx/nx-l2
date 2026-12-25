/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Warehouses. A keeper can first ask who wants something back which kind of items to show.
 *
 * @param sortsPrivate whether it asks for the warehouse of a player
 * @param sortsClan whether it asks for that of a clan
 * @param slots the most things in one; a client does not survive 300
 */
@Validated
@ConfigurationProperties("l2nx.warehouse")
public record WarehouseSettings(
        @DefaultValue("false") boolean sortsPrivate,
        @DefaultValue("false") boolean sortsClan,
        @DefaultValue Slots slots) {
    /**
     * Skills add to those of a player.
     *
     * @param dwarf of a dwarf
     * @param others of every other race
     * @param clan of a clan
     */
    public record Slots(
            @DefaultValue("120") @Positive @Max(299) int dwarf,
            @DefaultValue("100") @Positive @Max(299) int others,
            @DefaultValue("200") @Positive @Max(299) int clan) {}
}
