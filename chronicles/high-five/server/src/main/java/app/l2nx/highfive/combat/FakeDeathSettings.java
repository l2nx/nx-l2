/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A player that plays dead.
 *
 * @param sparedAfter it has got up: monsters do not attack it on sight for so long, 0 for no time
 * @param losesAttackers whether those who had it as their target have none when it lies down
 * @param endsWhenHurt whether a blow makes it get up
 */
@Validated
@ConfigurationProperties("l2nx.fake-death")
public record FakeDeathSettings(
        @DefaultValue("0s") @NotNull @DurationMin Duration sparedAfter,
        @DefaultValue("false") boolean losesAttackers,
        @DefaultValue("true") boolean endsWhenHurt) {}
