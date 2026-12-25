/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Walking by the keys.
 *
 * @param enabled whether a player may, or only by clicks
 */
@Validated
@ConfigurationProperties("l2nx.movement.keyboard")
public record KeyboardSettings(@DefaultValue("true") boolean enabled) {}
