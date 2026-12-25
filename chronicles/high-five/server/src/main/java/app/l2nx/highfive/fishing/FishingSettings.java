/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Fishing.
 *
 * @param enabled whether players can fish; game masters always can
 * @param championship the contest for the biggest fish
 */
@Validated
@ConfigurationProperties("l2nx.fishing")
public record FishingSettings(
        @DefaultValue("true") boolean enabled, @DefaultValue Championship championship) {
    /**
     * The five who have the biggest fish of the week win a prize.
     *
     * @param enabled whether it is held; one that begins needs a restart
     * @param prizeItem the id of the item they win, 57 for Adena
     * @param prizes how many of it, for the first to the fifth place
     */
    public record Championship(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("57") @Positive int prizeItem,

            @DefaultValue({"800000", "500000", "300000", "200000", "100000"}) @NotNull @Size(min = 5, max = 5)
            List<@PositiveOrZero Integer> prizes) {}
}
