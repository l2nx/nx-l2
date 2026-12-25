/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.undergroundColiseum;

import app.l2nx.highfive.schedule.RecurrenceSchedule;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The battles of parties in the Underground Coliseum.
 *
 * @param start of the battles, as an RFC 5545 rule in the time zone of the server. It names its day and minute itself;
 *     COUNT and INTERVAL do not work
 * @param length of the battles after a start
 * @param announced whether everybody is told when they begin and end
 * @param partySize members a party needs at least
 * @param resurrectionDelay after a death in the arena
 */
@Validated
@ConfigurationProperties("l2nx.underground-coliseum")
public record UndergroundColiseumSettings(
        @DefaultValue("FREQ=WEEKLY;BYDAY=FR,SA,SU;BYHOUR=21;BYMINUTE=0") @NotNull
        RecurrenceSchedule start,

        @DefaultValue("2h") @NotNull @DurationMin(minutes = 1)
        Duration length,

        @DefaultValue("false") boolean announced,
        @DefaultValue("7") @Min(1) int partySize,
        @DefaultValue("10s") @NotNull @DurationMin Duration resurrectionDelay) {}
