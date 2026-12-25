/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What one may hold.
 *
 * @param maxAdena in one bag, warehouse or vault, -1 for no limit; who holds more keeps it, and gets no more
 */
@Validated
@ConfigurationProperties("l2nx.item")
public record ItemSettings(
        @DefaultValue("99900000000") @PositiveOrZero long maxAdena) {
    public ItemSettings {
        if (maxAdena == -1) {
            maxAdena = Long.MAX_VALUE;
        }
    }
}
