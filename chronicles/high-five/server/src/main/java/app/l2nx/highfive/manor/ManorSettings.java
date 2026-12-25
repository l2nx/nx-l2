/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.LocalTime;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The manor: lords have crops grown and buy them. New times hold from the next change on.
 *
 * @param enabled whether there is one; one that begins needs a restart
 * @param changesAt so late in the day the plans of the lords for the next period come into force
 * @param maintenance so long after that nobody can deal with the manor
 * @param approvedAt so late in the day the plans for the next period are fixed
 */
@Validated
@ConfigurationProperties("l2nx.manor")
public record ManorSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("20:00") @NotNull LocalTime changesAt,
        @DefaultValue("6m") @NotNull @DurationMin Duration maintenance,
        @DefaultValue("04:30") @NotNull LocalTime approvedAt) {}
