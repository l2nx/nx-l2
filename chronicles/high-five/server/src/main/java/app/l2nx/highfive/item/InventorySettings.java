/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a player carries.
 *
 * @param slots the most things in the bag
 */
@Validated
@ConfigurationProperties("l2nx.inventory")
public record InventorySettings(@DefaultValue Slots slots) {
    /**
     * Skills add to them.
     *
     * @param dwarf of a dwarf
     * @param others of every other race
     * @param gameMaster of a game master of any race
     * @param questItems for quest items, which lie apart
     */
    public record Slots(
            @DefaultValue("100") @Positive int dwarf,
            @DefaultValue("80") @Positive int others,
            @DefaultValue("250") @Positive int gameMaster,
            @DefaultValue("100") @Positive int questItems) {
        /** So many things a client can name in one packet. */
        public int most() {
            return Math.max(gameMaster, Math.max(dwarf, others));
        }
    }
}
