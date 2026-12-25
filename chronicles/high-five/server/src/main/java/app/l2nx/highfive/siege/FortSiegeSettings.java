/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The battle for a fortress. The commanders and the flags of a fortress stand in {@code data/Forts.xml}.
 *
 * @param length after which the fortress stays with who holds it
 * @param minClanLevel for a clan that registers
 * @param maxAttackers clans that may register
 * @param flagsPerClan headquarters an attacker may put up
 * @param ownTerritoryOnly whether the owner of a castle may attack only the fortresses of its territory
 * @param barracksRestoredAfter the first commander has fallen, unless all of them have
 * @param merchantBackAfter the battle; while the Suspicious Merchant is there a clan can register for the next one
 */
@Validated
@ConfigurationProperties("l2nx.fort-siege")
public record FortSiegeSettings(
        @DefaultValue("1h") @NotNull @DurationMin(minutes = 1)
        Duration length,

        @DefaultValue("4") @PositiveOrZero int minClanLevel,
        @DefaultValue("500") @PositiveOrZero int maxAttackers,
        @DefaultValue("1") @PositiveOrZero int flagsPerClan,
        @DefaultValue("true") boolean ownTerritoryOnly,

        @DefaultValue("10m") @NotNull @DurationMin(minutes = 1)
        Duration barracksRestoredAfter,

        @DefaultValue("3h") @NotNull @DurationMin Duration merchantBackAfter) {}
