/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.Range;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Shops of NPCs.
 *
 * @param mostPerExchange how often a player can make the same exchange at once; the client lets nobody type more than 999999
 * @param buyingBack whether players can take back what they have just sold
 * @param freeOnlyForGameMasters whether only game masters can buy something that costs nothing
 * @param pricesRaised whether a price for which a player could sell the thing again with a profit is raised to that; taken when
 *     the lists of the shops are read
 * @param recipesSpent whether an exchange also takes what its list only asks to see, such as the recipe a blacksmith works by
 * @param tryingOn how players look at weapons and armor before they buy them
 * @param mall the item mall of the client
 */
@Validated
@ConfigurationProperties("l2nx.shop")
public record ShopSettings(
        @DefaultValue("10000") @Range(min = 1, max = 999_999)
        int mostPerExchange,

        @DefaultValue("true") boolean buyingBack,
        @DefaultValue("true") boolean freeOnlyForGameMasters,
        @DefaultValue("true") boolean pricesRaised,
        @DefaultValue("true") boolean recipesSpent,
        @DefaultValue TryingOn tryingOn,
        @DefaultValue Mall mall) {
    /**
     * @param enabled whether they can
     * @param lasts so long they see it on themselves
     * @param price in Adena, for each thing
     */
    public record TryingOn(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("5s") @NotNull @DurationMin Duration lasts,
            @DefaultValue("10") @PositiveOrZero int price) {}

    /**
     * The item mall of the client.
     *
     * @param enabled whether it has anything to sell; read at the start
     * @param paidWith the id of the item players pay with, 0 for the points of their account
     */
    public record Mall(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("0") @PositiveOrZero int paidWith) {}
}
