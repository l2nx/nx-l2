/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Ships.
 *
 * @param boats whether the ferries sail; read at the start
 * @param heardWithin so far from a harbour players hear what its ferry calls out
 */
@Validated
@ConfigurationProperties("l2nx.vehicle")
public record VehicleSettings(
        @DefaultValue("true") boolean boats,
        @DefaultValue("20000") @PositiveOrZero int heardWithin) {}
