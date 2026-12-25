/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The squares of the world. One without a player in it or beside it sleeps: its monsters stand still.
 *
 * @param alwaysAwake whether none of them ever sleeps, for a lot more load on the processor
 * @param neighborsWakeAfter so long after a player has come, the squares around wake up; its own does at once
 * @param sleepAfter so long after the last player has gone
 */
@Validated
@ConfigurationProperties("l2nx.world.regions")
public record WorldRegionSettings(
        @DefaultValue("false") boolean alwaysAwake,
        @DefaultValue("1s") @NotNull @DurationMin Duration neighborsWakeAfter,
        @DefaultValue("90s") @NotNull @DurationMin Duration sleepAfter) {}
