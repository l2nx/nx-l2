/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Where a player comes back to.
 *
 * @param anywhereInTown at one of the points of the town by chance, not always at the first
 */
@Validated
@ConfigurationProperties("l2nx.respawn")
public record RespawnSettings(@DefaultValue("true") boolean anywhereInTown) {}
