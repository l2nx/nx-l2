/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Augmenting: a life stone gives an item options.
 *
 * @param weaponsByTable whether the chances for weapons are those of {@code retailchances.xml} and of {@code colors}, as in the
 *     official game, or those of {@code own}; a change needs a restart
 * @param jewelryByTable whether the chances for jewelry are those of {@code retailchances_accessory.xml}; a change needs a
 *     restart
 * @param colors for weapons by the table
 * @param own for what does not go by a table
 * @param refusedItems ids of items nobody can augment, besides hero, shadow, common and time-limited ones
 * @param pvpItems whether PvP items can be augmented
 * @param tradable whether an augmented item can be traded, sold and dropped
 * @param destroyable whether an augmented item can be destroyed and crystallized
 */
@Validated
@ConfigurationProperties("l2nx.augmentation")
public record AugmentationSettings(
        @DefaultValue("true") boolean weaponsByTable,
        @DefaultValue("true") boolean jewelryByTable,
        @DefaultValue Colors colors,
        @DefaultValue Own own,

        @DefaultValue({
            "6656", "6657", "6658", "6659", "6660", "6661", "6662", "8191", "10170", "10314", "13740", "13741", "13742",
            "13743", "13744", "13745", "13746", "13747", "13748", "14592", "14593", "14594", "14595", "14596", "14597",
            "14598", "14599", "14600", "14664", "14665", "14666", "14667", "14668", "14669", "14670", "14671", "14672",
            "14801", "14802", "14803", "14804", "14805", "14806", "14807", "14808", "14809", "15282", "15283", "15284",
            "15285", "15286", "15287", "15288", "15289", "15290", "15291", "15292", "15293", "15294", "15295", "15296",
            "15297", "15298", "15299", "16025", "16026", "21712", "22173", "22174", "22175"
        })
        @NotNull
        Set<Integer> refusedItems,

        @DefaultValue("false") boolean pvpItems,
        @DefaultValue("false") boolean tradable,
        @DefaultValue("true") boolean destroyable) {
    /**
     * How often the second option is yellow, blue, purple or red, in this order, in percent: 100 together. Purple and red ones
     * always give a skill.
     *
     * @param noGrade for a life stone of no grade
     * @param midGrade for one of the middle grade
     * @param highGrade for one of the high grade
     * @param topGrade for one of the top grade
     */
    public record Colors(
            @DefaultValue({"55", "35", "7", "3"}) @NotNull List<@PositiveOrZero Integer> noGrade,
            @DefaultValue({"55", "35", "7", "3"}) @NotNull List<@PositiveOrZero Integer> midGrade,
            @DefaultValue({"55", "35", "7", "3"}) @NotNull List<@PositiveOrZero Integer> highGrade,
            @DefaultValue({"55", "35", "7", "3"}) @NotNull List<@PositiveOrZero Integer> topGrade) {
        public Colors {
            requireFourOfAHundred("no-grade", noGrade);
            requireFourOfAHundred("mid-grade", midGrade);
            requireFourOfAHundred("high-grade", highGrade);
            requireFourOfAHundred("top-grade", topGrade);
        }

        private static void requireFourOfAHundred(String name, List<Integer> chances) {
            if ((chances.size() != 4)
                    || (chances.stream().mapToInt(Integer::intValue).sum() != 100)) {
                throw new IllegalArgumentException(
                        "l2nx.augmentation.colors.%s is four numbers, 100 together, not %s".formatted(name, chances));
            }
        }
    }

    /**
     * In percent.
     *
     * @param skill that a weapon gets a skill
     * @param glow that a weapon glows
     * @param baseStat that a weapon without a skill gets STR, CON, INT or MEN
     * @param jewelrySkill that jewelry gets a skill
     */
    public record Own(
            @DefaultValue Skill skill,
            @DefaultValue Glow glow,
            @DefaultValue("1") @Min(0) @Max(100) int baseStat,
            @DefaultValue("0") @Min(0) @Max(100) int jewelrySkill) {}

    /**
     * @param noGrade for a life stone of no grade
     * @param midGrade for one of the middle grade
     * @param highGrade for one of the high grade
     * @param topGrade for one of the top grade
     */
    public record Skill(
            @DefaultValue("15") @Min(0) @Max(100) int noGrade,
            @DefaultValue("30") @Min(0) @Max(100) int midGrade,
            @DefaultValue("45") @Min(0) @Max(100) int highGrade,
            @DefaultValue("60") @Min(0) @Max(100) int topGrade) {}

    /**
     * @param noGrade for a life stone of no grade
     * @param midGrade for one of the middle grade
     * @param highGrade for one of the high grade
     * @param topGrade for one of the top grade
     */
    public record Glow(
            @DefaultValue("0") @Min(0) @Max(100) int noGrade,
            @DefaultValue("40") @Min(0) @Max(100) int midGrade,
            @DefaultValue("70") @Min(0) @Max(100) int highGrade,
            @DefaultValue("100") @Min(0) @Max(100) int topGrade) {}
}
