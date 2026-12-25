/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.punishment;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.LocalTime;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The button by which players report a bot.
 *
 * @param enabled whether it works; one that begins needs a restart
 * @param pointsAt so late in the day everybody may report again as often as a day allows; a new time holds from the next day on.
 *     The client tells players that it is at noon
 * @param pause between two reports of a player, and of an address
 * @param ownClan whether players may report members of their own clan
 */
@Validated
@ConfigurationProperties("l2nx.bot-reports")
public record BotReportSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("12:00") @NotNull LocalTime pointsAt,
        @DefaultValue("30m") @NotNull @DurationMin Duration pause,
        @DefaultValue("false") boolean ownClan) {}
