/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.hibernate.validator.constraints.Range;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How much more the server gives than the official game. A rate may be a fraction, 1 is the official game and 0 gives
 * nothing. What {@code //setconfig} has set holds until the server stops, whatever is written here.
 *
 * @param xp experience for a kill
 * @param sp skill points for a kill
 * @param partyXp what a party gets on top, in experience
 * @param partySp what a party gets on top, in skill points
 * @param monsterLevelGap a monster gives nothing to who is so many levels above or below it
 * @param karmaLost experience works off karma so many times slower; -1 for the rate of {@code xp}, so that more experience
 *     frees nobody sooner
 * @param karmaXpLost the experience a player with karma loses at death
 * @param extractable what comes out of items that hold others
 * @param manor seeds, crops and what a harvest gives
 * @param siegeGuardPrice the price of the guards a castle hires
 */
@Validated
@ConfigurationProperties("l2nx.rates")
public record RatesSettings(
        @DefaultValue("1") @PositiveOrZero float xp,
        @DefaultValue("1") @PositiveOrZero float sp,
        @DefaultValue("1") @PositiveOrZero float partyXp,
        @DefaultValue("1") @PositiveOrZero float partySp,
        @DefaultValue("11") @PositiveOrZero int monsterLevelGap,
        @DefaultValue("-1") float karmaLost,
        @DefaultValue("1") @PositiveOrZero float karmaXpLost,
        @DefaultValue("1") @PositiveOrZero float extractable,
        @DefaultValue("1") @PositiveOrZero int manor,
        @DefaultValue("1") @PositiveOrZero float siegeGuardPrice,
        @DefaultValue Drop drop,
        @DefaultValue Quest quest,
        @DefaultValue Vitality vitality,
        @DefaultValue Hellbound hellbound,
        @DefaultValue Pet pet,
        @DefaultValue RaidExtra raidExtra,
        @DefaultValue PlayerLoss playerLoss,
        @DefaultValue MurdererLoss murdererLoss) {
    public RatesSettings {
        if ((karmaLost <= 0) && (karmaLost != -1)) {
            throw new IllegalArgumentException("karma-lost is more than 0, or -1, but not " + karmaLost);
        }
    }

    @Override
    public float karmaLost() {
        if (karmaLost > 0) {
            return karmaLost;
        }
        return xp > 0 ? xp : 1;
    }

    private static void requireBelow(int from, int to) {
        if (from >= to) {
            throw new IllegalArgumentException("from (%d) has to be below to (%d)".formatted(from, to));
        }
    }

    /**
     * What a monster leaves. Chance and amount multiply each other: five times both is 25 times as much.
     *
     * @param chanceByItem instead of the chances below, for single items; {@code 57x1.5, 21747x0}
     * @param amountByItem instead of the amounts below, for single items
     * @param mostOfMonster kinds of things at once; what always falls comes on top
     * @param mostOfRaid the same for a raid boss
     * @param eventLevelGap a monster more than so many levels below the player leaves nothing of an event
     */
    public record Drop(
            @DefaultValue Chance chance,
            @DefaultValue Amount amount,

            @DefaultValue({"57x1", "21747x0", "21748x0", "21749x0"})
            List<ItemRate> chanceByItem,

            @DefaultValue({
                "57x1", "6656x1", "6657x1", "6658x1", "6659x1", "6660x1", "6661x1", "6662x1", "8191x1", "10170x1",
                "10314x1"
            })
            List<ItemRate> amountByItem,

            @DefaultValue("2") @PositiveOrZero int mostOfMonster,
            @DefaultValue("7") @PositiveOrZero int mostOfRaid,
            @DefaultValue AdenaGap adenaGap,
            @DefaultValue ItemGap itemGap,
            @DefaultValue("9") @PositiveOrZero int eventLevelGap) {
        /** @return {@code null} when the item has no chance of its own */
        public Float chanceOf(int itemId) {
            return of(chanceByItem, itemId);
        }

        /** @return {@code null} when the item has no amount of its own */
        public Float amountOf(int itemId) {
            return of(amountByItem, itemId);
        }

        private static Float of(List<ItemRate> rates, int itemId) {
            for (ItemRate rate : rates) {
                if (rate.itemId() == itemId) {
                    return rate.rate();
                }
            }
            return null;
        }
    }

    /**
     * How likely a thing is left.
     *
     * @param monster by a monster
     * @param spoil to who spoils it
     * @param herb of herbs
     * @param raid by a raid boss
     */
    public record Chance(
            @DefaultValue("1") @PositiveOrZero float monster,
            @DefaultValue("1") @PositiveOrZero float spoil,
            @DefaultValue("1") @PositiveOrZero float herb,
            @DefaultValue("1") @PositiveOrZero float raid) {}

    /**
     * How much of a thing is left.
     *
     * @param monster by a monster
     * @param spoil to who spoils it
     * @param herb of herbs
     * @param raid by a raid boss
     */
    public record Amount(
            @DefaultValue("1") @PositiveOrZero float monster,
            @DefaultValue("1") @PositiveOrZero float spoil,
            @DefaultValue("1") @PositiveOrZero float herb,
            @DefaultValue("1") @PositiveOrZero float raid) {}

    /**
     * Adena becomes less likely the higher the player stands above the monster.
     *
     * @param from levels above it
     * @param to levels above it, where the chance is the least
     * @param least in percent
     */
    public record AdenaGap(
            @DefaultValue("8") @PositiveOrZero int from,
            @DefaultValue("15") @PositiveOrZero int to,
            @DefaultValue("10") @Range(min = 0, max = 100) double least) {
        public AdenaGap {
            requireBelow(from, to);
        }
    }

    /**
     * The same for everything else.
     *
     * @param from levels above the monster
     * @param to levels above it, where the chance is the least
     * @param least in percent
     */
    public record ItemGap(
            @DefaultValue("5") @PositiveOrZero int from,
            @DefaultValue("10") @PositiveOrZero int to,
            @DefaultValue("10") @Range(min = 0, max = 100) double least) {
        public ItemGap {
            requireBelow(from, to);
        }
    }

    /**
     * Quest items and rewards.
     *
     * @param itemDrop items a monster leaves for a quest; the fraction is the chance of one more, and never more than the quest asks for
     * @param xp experience of a reward
     * @param sp skill points of a reward
     * @param adena adena of a reward
     * @param reward any other item of a reward
     * @param byKind whether the rates below count, else {@code reward} is for all of them
     * @param potion potions of a reward
     * @param scroll scrolls of a reward
     * @param recipe recipes of a reward
     * @param material materials of a reward
     */
    public record Quest(
            @DefaultValue("1") @PositiveOrZero float itemDrop,
            @DefaultValue("1") @PositiveOrZero float xp,
            @DefaultValue("1") @PositiveOrZero float sp,
            @DefaultValue("1") @PositiveOrZero float adena,
            @DefaultValue("1") @PositiveOrZero float reward,
            @DefaultValue("false") boolean byKind,
            @DefaultValue("1") @PositiveOrZero float potion,
            @DefaultValue("1") @PositiveOrZero float scroll,
            @DefaultValue("1") @PositiveOrZero float recipe,
            @DefaultValue("1") @PositiveOrZero float material) {}

    /**
     * Experience for who has vitality left, and how vitality comes and goes.
     *
     * @param level1 at the lowest level of vitality
     * @param level2 at the second
     * @param level3 at the third
     * @param level4 at the highest
     * @param gained what a kill gives
     * @param lost what a kill takes
     * @param peaceZone what comes back in a peace zone
     * @param offline what comes back while the player is away
     */
    public record Vitality(
            @DefaultValue("1.5") @PositiveOrZero float level1,
            @DefaultValue("2") @PositiveOrZero float level2,
            @DefaultValue("2.5") @PositiveOrZero float level3,
            @DefaultValue("3") @PositiveOrZero float level4,
            @DefaultValue("1") @PositiveOrZero float gained,
            @DefaultValue("0.6") @PositiveOrZero float lost,
            @DefaultValue("1") @PositiveOrZero float peaceZone,
            @DefaultValue("4") @PositiveOrZero float offline) {}

    /**
     * The trust that opens Hellbound.
     *
     * @param trustGained what brings it up
     * @param trustLost what brings it down
     */
    public record Hellbound(
            @DefaultValue("1") @PositiveOrZero float trustGained,
            @DefaultValue("1") @PositiveOrZero float trustLost) {}

    /**
     * Pets.
     *
     * @param xp experience of a pet
     * @param sinEaterXp experience of the Sin Eater
     * @param food how much a meal feeds
     */
    public record Pet(
            @DefaultValue("1") @PositiveOrZero float xp,
            @DefaultValue("1") @PositiveOrZero float sinEaterXp,
            @DefaultValue("1") @PositiveOrZero int food) {}

    /**
     * Something more from raid bosses, but not from the grand ones.
     *
     * @param enabled whether there is any
     * @param minLevel of the boss
     * @param maxLevel of the boss
     * @param items an item, how many of it and the chance: {@code "4356x1-2 100%"}
     */
    public record RaidExtra(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("40") @PositiveOrZero int minLevel,
            @DefaultValue("999") @PositiveOrZero int maxLevel,
            @DefaultValue("4356x1-2 100%") List<ExtraDrop> items) {}

    /**
     * What a player loses to a monster.
     *
     * @param most things lost at one death
     * @param chance in percent that anything is lost at all
     * @param carried in percent for each thing in the bag
     * @param worn in percent for each piece of equipment that is worn
     * @param weapon in percent for the weapon in the hand
     */
    public record PlayerLoss(
            @DefaultValue("0") @PositiveOrZero int most,
            @DefaultValue("0") @Range(min = 0, max = 100) int chance,
            @DefaultValue("0") @Range(min = 0, max = 100) int carried,
            @DefaultValue("0") @Range(min = 0, max = 100) int worn,
            @DefaultValue("0") @Range(min = 0, max = 100) int weapon) {}

    /**
     * What a player with karma loses.
     *
     * @param most things lost at one death
     * @param chance in percent that anything is lost at all
     * @param carried in percent for each thing in the bag
     * @param worn in percent for each piece of equipment that is worn
     * @param weapon in percent for the weapon in the hand
     */
    public record MurdererLoss(
            @DefaultValue("10") @PositiveOrZero int most,
            @DefaultValue("40") @Range(min = 0, max = 100) int chance,
            @DefaultValue("50") @Range(min = 0, max = 100) int carried,
            @DefaultValue("40") @Range(min = 0, max = 100) int worn,
            @DefaultValue("10") @Range(min = 0, max = 100) int weapon) {}
}
