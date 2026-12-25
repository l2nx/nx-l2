/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Where players connect.
 *
 * @param host an address, no name: a name would need DNS at the start. High Five connects over IPv4 only
 * @param port 0 lets the system pick a free one; the login server is told the one that is open
 */
@Validated
@ConfigurationProperties("l2nx.game.client")
public record GameClientSettings(
        @DefaultValue("0.0.0.0") @NotBlank String host,
        @DefaultValue("7777") @Min(0) @Max(65_535) int port) {}
