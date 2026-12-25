/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The lottery.
 *
 * @param enabled whether it is held; one that begins needs a restart
 * @param firstPrize Adena in the pot when nothing is left from the time before
 * @param ticketPrice in Adena
 * @param shareOfFive of the pot, for all together who have five right numbers; 0.6 is 60 percent
 * @param shareOfFour the same for four right numbers
 * @param shareOfThree the same for three right numbers. The three shares together are 1 at most
 * @param prizeOfFewer in Adena, for each ticket with one or two right numbers
 */
@Validated
@ConfigurationProperties("l2nx.lottery")
public record LotterySettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("50000") @PositiveOrZero long firstPrize,
        @DefaultValue("2000") @Positive long ticketPrice,
        @DefaultValue("0.6") @PositiveOrZero double shareOfFive,
        @DefaultValue("0.2") @PositiveOrZero double shareOfFour,
        @DefaultValue("0.2") @PositiveOrZero double shareOfThree,
        @DefaultValue("200") @PositiveOrZero long prizeOfFewer) {
    public LotterySettings {
        // 0.6, 0.2 and 0.2 are a little more than 1 as doubles.
        if (shareOfFive + shareOfFour + shareOfThree > 1.000_001) {
            throw new IllegalArgumentException(
                    "l2nx.lottery pays out more than there is: the shares are over 1 together");
        }
    }
}
