/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Soul crystals, which grow by the death of some monsters.
 *
 * @param chance so many times the chance of the data, up to always; taken when the data are read
 */
@Validated
@ConfigurationProperties("l2nx.soul-crystal")
public record SoulCrystalSettings(
        @DefaultValue("1") @PositiveOrZero double chance) {}
