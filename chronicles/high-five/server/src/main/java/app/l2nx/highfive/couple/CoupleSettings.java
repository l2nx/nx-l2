/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.Range;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Two players become engaged by {@code .engage}, marry at Andromeda, the wedding priest, and part by {@code .divorce}. Andromeda stands nowhere at
 * first: whoever runs the server places the NPC 50007 with a file in {@code data/spawns}, or nobody can marry.
 *
 * @param enabled whether they can
 * @param price of a wedding in Adena, for each of the two
 * @param punishesInfidelity whether somebody who is married and proposes to another one is punished
 * @param sameSex whether two of the same sex can marry
 * @param formalWear whether both have to wear it at the wedding
 * @param divorcePercent of the Adena in the bag, which goes to the other one when somebody leaves a marriage
 * @param teleport to the other one, by {@code .gotolove}
 */
@Validated
@ConfigurationProperties("l2nx.couple")
public record CoupleSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("250000000") @PositiveOrZero int price,
        @DefaultValue("true") boolean punishesInfidelity,
        @DefaultValue("false") boolean sameSex,
        @DefaultValue("true") boolean formalWear,
        @DefaultValue("20") @Range(max = 100) int divorcePercent,
        @DefaultValue Teleport teleport) {
    /**
     * @param enabled whether there is one
     * @param price in Adena
     * @param castTime during which one stands still
     */
    public record Teleport(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("50000") @PositiveOrZero int price,
            @DefaultValue("1m") @NotNull @DurationMin Duration castTime) {}
}
