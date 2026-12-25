/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a clan has of its fortress, and how long.
 *
 * @param tributeEvery how often the clan gets its Blood Oaths and, under a contract with a castle, pays and gets supplies;
 *     a change holds from the next owner on
 * @param bloodOaths each time
 * @param tribute in Adena, for a fortress under a contract; a clan that cannot pay loses the contract
 * @param maxSupplyLevel each tribute raises the supplies by one level; there are chests for 21
 * @param heldFor after which the rebels take the fortress back, 0 for never; an end instead of never holds from the next
 *     owner or start on
 */
@Validated
@ConfigurationProperties("l2nx.fortress")
public record FortressSettings(
        @DefaultValue("6h") @NotNull @DurationMin(minutes = 1)
        Duration tributeEvery,

        @DefaultValue("1") @PositiveOrZero int bloodOaths,
        @DefaultValue("25000") @PositiveOrZero int tribute,
        @DefaultValue("6") @PositiveOrZero @Max(21) int maxSupplyLevel,
        @DefaultValue("7d") @NotNull @DurationMin Duration heldFor) {
    public boolean isHeldForever() {
        return heldFor.isZero();
    }
}
