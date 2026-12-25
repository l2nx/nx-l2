/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import jakarta.validation.constraints.NotNull;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Enchanting weapons and armor.
 *
 * @param refusedItems ids of items no scroll works on, besides those whose data say so
 * @param overEnchantedTakenAway whether players lose an item enchanted higher than any scroll can, with a line in the audit log;
 *     never game masters
 */
@Validated
@ConfigurationProperties("l2nx.enchant")
public record EnchantSettings(
        @DefaultValue({
            "7816", "7817", "7818", "7819", "7820", "7821", "7822", "7823", "7824", "7825", "7826", "7827", "7828",
            "7829", "7830", "7831", "13293", "13294", "13296"
        })
        @NotNull
        Set<Integer> refusedItems,

        @DefaultValue("true") boolean overEnchantedTakenAway) {}
