/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet;

import jakarta.validation.constraints.PositiveOrZero;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Pets.
 *
 * @param slots of the bag of a pet
 * @param hpRegeneration in percent, how fast its HP come back
 * @param mpRegeneration in percent, how fast its MP come back
 * @param rentedAt ids of the NPCs that rent out pets to ride on
 */
@Validated
@ConfigurationProperties("l2nx.pet")
public record PetSettings(
        @DefaultValue("12") @PositiveOrZero int slots,
        @DefaultValue("100") @PositiveOrZero double hpRegeneration,
        @DefaultValue("100") @PositiveOrZero double mpRegeneration,
        @DefaultValue("30827") Set<Integer> rentedAt) {}
