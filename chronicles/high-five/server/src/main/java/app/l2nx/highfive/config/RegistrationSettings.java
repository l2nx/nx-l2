/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What this server asks the login server for the first time; afterwards it keeps the id it was given.
 *
 * @param serverId also decides the name in the server list: 1 is Bartz
 * @param acceptOtherId whether another id will do when this one is taken
 */
@Validated
@ConfigurationProperties("l2nx.game.registration")
public record RegistrationSettings(
        @DefaultValue("1") @PositiveOrZero int serverId,
        @DefaultValue("true") boolean acceptOtherId) {}
