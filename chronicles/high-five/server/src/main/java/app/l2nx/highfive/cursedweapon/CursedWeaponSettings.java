/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cursedweapon;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Zariche and Akamanah.
 *
 * @param enabled whether they are in the game; read at the start
 */
@Validated
@ConfigurationProperties("l2nx.cursed-weapon")
public record CursedWeaponSettings(@DefaultValue("true") boolean enabled) {}
