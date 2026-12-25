/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mount;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Where players may ride.
 *
 * @param inSieges whether everybody rides on in the zone of a siege; otherwise only the lord of the castle does, on a
 *     strider or a wyvern
 */
@Validated
@ConfigurationProperties("l2nx.mount")
public record MountSettings(
        @DefaultValue("false") boolean inSieges,
        @DefaultValue Wyvern wyvern) {
    /**
     * When the wyvern managers exchange a strider for a wyvern.
     *
     * @param inSieges whether they do it for every lord during a siege, and not only for the lord of a castle
     * @param always whether nothing stops them: neither a siege nor the Seal of Strife in the hands of Dusk
     */
    public record Wyvern(
            @DefaultValue("false") boolean inSieges,
            @DefaultValue("false") boolean always) {}
}
