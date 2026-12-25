/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import java.util.List;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The contest of the Seven Signs.
 *
 * @param mammonsAnnounced whether everybody is told where the merchant and the blacksmith of Mammon are
 * @param mammonsOnlyForWinners whether these two deal only with the side that has won and holds their seal
 * @param catacombsAlwaysOpen whether everybody may enter them at any time, on a side or not
 * @param necropolisesAlwaysOpen whether everybody may enter them at any time, on a side or not
 * @param maxContribution points one player may bring in seal stones in one period
 * @param duskClosedToLords whether a clan that holds a castle is refused by Dusk
 * @param dawnFee in Adena, for who joins Dawn after the second class transfer without a castle of the clan; a
 *     certificate is taken instead, if there is one. 0 asks for neither
 */
@Validated
@ConfigurationProperties("l2nx.seven-signs")
public record SevenSignsSettings(
        @DefaultValue("false") boolean mammonsAnnounced,
        @DefaultValue("true") boolean mammonsOnlyForWinners,
        @DefaultValue("false") boolean catacombsAlwaysOpen,
        @DefaultValue("false") boolean necropolisesAlwaysOpen,
        @DefaultValue("1000000") @PositiveOrZero int maxContribution,
        @DefaultValue("true") boolean duskClosedToLords,
        @DefaultValue("50000") @PositiveOrZero int dawnFee,
        @DefaultValue Certificate certificate,
        @DefaultValue Gates gates,
        @DefaultValue Festival festival) {
    /**
     * With one of these a player joins Dawn without the fee. The lord of a castle, if on the side of Dawn, buys them from
     * the chamberlain.
     *
     * @param item id of it
     * @param price in Adena, of one
     * @param bundle how many are sold at once
     * @param perCastle how many a castle sells in one period
     */
    public record Certificate(
            @DefaultValue("6388") @Positive int item,
            @DefaultValue("1000") @PositiveOrZero int price,
            @DefaultValue("10") @Positive int bundle,
            @DefaultValue("300") @PositiveOrZero int perCastle) {
        public long bundlePrice() {
            return (long) price * bundle;
        }
    }

    /**
     * What the defence of the gates and walls of a castle is multiplied by, depending on who holds the Seal of Strife.
     *
     * @param dawnPhysical against physical attacks, while Dawn holds it
     * @param dawnMagic against magic, while Dawn holds it
     * @param duskPhysical against physical attacks, while Dusk holds it
     * @param duskMagic against magic, while Dusk holds it
     */
    public record Gates(
            @DefaultValue("1.1") @Positive double dawnPhysical,
            @DefaultValue("1.1") @Positive double dawnMagic,
            @DefaultValue("0.8") @Positive double duskPhysical,
            @DefaultValue("0.8") @Positive double duskMagic) {}

    /**
     * The Festival of Darkness, held again and again while the sides compete. The times count from its beginning. Changed
     * times hold from the next period on.
     *
     * @param minParty players a party needs
     * @param firstAfter from the start of the server or of the period until parties may sign up
     * @param pause from the end of one festival to the beginning of the next; parties may sign up in it after a minute
     * @param length of a festival
     * @param monstersAt when the monsters come
     * @param gatheredAt when those without a target go to the middle
     * @param moreMonstersAt when the archers come
     * @param gatheredAgainAt when those without a target go to the middle once more
     * @param chestsAt when the chests come
     */
    public record Festival(
            @DefaultValue("5") @Positive int minParty,
            @DefaultValue("2m") @NotNull @DurationMin Duration firstAfter,

            @DefaultValue("20m") @NotNull @DurationMin(minutes = 1)
            Duration pause,

            @DefaultValue("18m") @NotNull Duration length,
            @DefaultValue("2m") @NotNull @DurationMin Duration monstersAt,
            @DefaultValue("5m") @NotNull Duration gatheredAt,
            @DefaultValue("9m") @NotNull Duration moreMonstersAt,
            @DefaultValue("12m") @NotNull Duration gatheredAgainAt,
            @DefaultValue("15m") @NotNull Duration chestsAt) {
        public Festival {
            final List<Duration> times =
                    List.of(monstersAt, gatheredAt, moreMonstersAt, gatheredAgainAt, chestsAt, length);
            if (!times.equals(times.stream().sorted().toList())) {
                throw new IllegalArgumentException(
                        "monsters-at, gathered-at, more-monsters-at, gathered-again-at, chests-at and length have to"
                                + " follow each other, but are " + times);
            }
        }

        /** How long parties may sign up. */
        public Duration signup() {
            return pause.minusMinutes(1);
        }

        /** From the beginning of one festival to that of the next. */
        public Duration cycle() {
            return pause.plus(length);
        }
    }
}
