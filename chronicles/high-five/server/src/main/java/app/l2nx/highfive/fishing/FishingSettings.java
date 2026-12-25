/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Fishing.
 *
 * @param enabled whether players can fish; game masters always can
 */
@Validated
@ConfigurationProperties("l2nx.fishing")
public record FishingSettings(@DefaultValue("true") boolean enabled) {}
