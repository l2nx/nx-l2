/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.punishment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Against bots: who has killed enough monsters reads a code from a picture and types it in.
 *
 * @param enabled whether anybody is asked
 * @param kills more than so many monsters
 * @param killsSpread so many kills later at most, by chance
 * @param killsForgottenAfter without a kill the count begins again
 * @param answerWithin the time for the answer, all attempts together
 * @param attempts with a wrong code, the last of them brings the punishment
 * @param punishment of who fails
 * @param jail when that is the punishment
 */
@Validated
@ConfigurationProperties("l2nx.captcha")
public record CaptchaSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("100") @PositiveOrZero int kills,
        @DefaultValue("50") @PositiveOrZero int killsSpread,
        @DefaultValue("1d") @NotNull @DurationMin Duration killsForgottenAfter,

        @DefaultValue("1m") @NotNull @DurationMin(seconds = 1)
        Duration answerWithin,

        @DefaultValue("2") @Positive int attempts,
        @DefaultValue("town") @NotNull Punishment punishment,
        @DefaultValue Jail jail) {
    public enum Punishment {
        /** The player is moved to the nearest town. */
        TOWN,
        /** The player has to log in again. */
        KICK,
        JAIL,
        /** The character is banned for ever. */
        BAN
    }

    /**
     * @param length 0 for ever
     * @param doubles whether each further time within 24 hours of the last one is twice as long, up to a day
     */
    public record Jail(
            @DefaultValue("2m") @NotNull @DurationMin Duration length,
            @DefaultValue("false") boolean doubles) {}
}
