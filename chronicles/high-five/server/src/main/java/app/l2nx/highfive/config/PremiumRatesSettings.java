/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How much more a player with premium gets, on top of the rates of the server. Raid bosses and herbs give no more, except for
 * the single items named here.
 *
 * @param xp experience for a kill
 * @param sp skill points for a kill
 */
@Validated
@ConfigurationProperties("l2nx.premium.rates")
public record PremiumRatesSettings(
        @DefaultValue("2") @PositiveOrZero float xp,
        @DefaultValue("2") @PositiveOrZero float sp,
        @DefaultValue Drop drop,
        @DefaultValue Spoil spoil,
        @DefaultValue Quest quest) {
    /**
     * What a monster leaves. Chance and amount multiply each other.
     *
     * @param chance of a thing to fall
     * @param amount of it
     * @param chanceByItem instead of the chance, for single items; {@code 57x2} for twice the chance of adena
     * @param amountByItem instead of the amount, for single items
     */
    public record Drop(
            @DefaultValue("1") @PositiveOrZero float chance,
            @DefaultValue("2") @PositiveOrZero float amount,

            @DefaultValue({
                "57x2", "6656x1", "6657x1", "6658x1", "6659x1", "6660x1", "6661x1", "6662x1", "8191x1", "10170x1",
                "10314x1"
            })
            List<ItemRate> chanceByItem,

            @DefaultValue({
                "57x2", "6656x1", "6657x1", "6658x1", "6659x1", "6660x1", "6661x1", "6662x1", "8191x1", "10170x1",
                "10314x1"
            })
            List<ItemRate> amountByItem) {
        /** @return {@code null} when the item has no chance of its own */
        public Float chanceOf(int itemId) {
            return ItemRate.rateOf(chanceByItem, itemId);
        }

        /** @return {@code null} when the item has no amount of its own */
        public Float amountOf(int itemId) {
            return ItemRate.rateOf(amountByItem, itemId);
        }
    }

    /**
     * What a spoiler takes from a corpse.
     *
     * @param chance of a thing to be there
     * @param amount of it
     */
    public record Spoil(
            @DefaultValue("1") @PositiveOrZero float chance,
            @DefaultValue("2") @PositiveOrZero float amount) {}

    /**
     * What a quest gives.
     *
     * @param xp experience
     * @param sp skill points
     */
    public record Quest(
            @DefaultValue("1") @PositiveOrZero float xp,
            @DefaultValue("1") @PositiveOrZero float sp) {}
}
