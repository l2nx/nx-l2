/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.death;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What becomes of a player that has died.
 *
 * @param disconnectsAfterAnHour of lying there
 * @param costsXp whether a death costs experience, and a level when too little is left
 */
@Validated
@ConfigurationProperties("l2nx.death")
public record DeathSettings(
        @DefaultValue("false") boolean disconnectsAfterAnHour,
        @DefaultValue("true") boolean costsXp) {}
