/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The race of the monsters in Dion.
 *
 * @param enabled whether it is run and bets are taken; one that begins needs a restart
 */
@Validated
@ConfigurationProperties("l2nx.monster-race")
public record MonsterRaceSettings(@DefaultValue("true") boolean enabled) {}
