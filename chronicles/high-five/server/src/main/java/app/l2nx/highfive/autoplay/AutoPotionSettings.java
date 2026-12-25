/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay;

import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.hibernate.validator.constraints.Range;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A character drinks potions by itself: {@code .apon} and {@code .apoff}.
 *
 * @param enabled whether it can
 * @param inOlympiad whether also in a match of the Olympiad
 * @param minLevel of a character that may
 * @param hp when its HP are low
 * @param cp when its CP are low
 * @param mp when its MP are low
 */
@Validated
@ConfigurationProperties("l2nx.autoplay.potions")
public record AutoPotionSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("false") boolean inOlympiad,
        @DefaultValue("1") @PositiveOrZero int minLevel,
        @DefaultValue Hp hp,
        @DefaultValue Cp cp,
        @DefaultValue Mp mp) {
    /**
     * @param below so many percent
     * @param items ids of the potions, the first one that is in the bag; none turns it off
     */
    public record Hp(
            @DefaultValue("70") @Range(max = 100) int below,
            @DefaultValue({"1540", "1539", "1061", "1060"}) List<Integer> items) {}

    /**
     * @param below so many percent
     * @param items ids of the potions, the first one that is in the bag; none turns it off
     */
    public record Cp(
            @DefaultValue("70") @Range(max = 100) int below,
            @DefaultValue({"5592", "5591"}) List<Integer> items) {}

    /**
     * @param below so many percent
     * @param items ids of the potions, the first one that is in the bag; none turns it off
     */
    public record Mp(
            @DefaultValue("70") @Range(max = 100) int below,
            @DefaultValue("728") List<Integer> items) {}
}
