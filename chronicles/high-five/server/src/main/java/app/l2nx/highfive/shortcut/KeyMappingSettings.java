/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The keys a player has set in the client.
 *
 * @param kept by the server, so that the player finds them on another computer
 */
@Validated
@ConfigurationProperties("l2nx.key-mapping")
public record KeyMappingSettings(@DefaultValue("true") boolean kept) {}
