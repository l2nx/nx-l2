/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Nevit's Blessing: hunting and new levels earn points, enough of them bring the blessing.
 *
 * @param enabled whether there is any, and with it the bonus of recommendations
 * @param pointsNeeded the blessing comes with more than so many
 * @param blessingLasts so long
 * @param huntingTime so much hunting in a day earns points
 * @param blessedAnyTime whether the blessing also comes when the hunting time of the day is used up, and gives a new one when it
 *     ends
 */
@Validated
@ConfigurationProperties("l2nx.nevit")
public record NevitSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("7200") @Positive int pointsNeeded,
        @DefaultValue("3m") @NotNull @DurationMin Duration blessingLasts,
        @DefaultValue("4h") @NotNull @DurationMin Duration huntingTime,
        @DefaultValue("false") boolean blessedAnyTime) {}
