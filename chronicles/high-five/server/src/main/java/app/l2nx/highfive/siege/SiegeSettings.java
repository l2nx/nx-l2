/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import java.util.List;
import org.hibernate.validator.constraints.Range;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The siege of a castle. Its day and hour stand in {@code config/SiegeSchedule.xml}, the towers of a castle and the most
 * mercenaries it may hire in {@code data/Castles.xml}.
 *
 * @param weeksBetween from one siege of a castle to the next
 * @param length after which the castle stays with who holds it
 * @param minClanLevel for a clan that registers; the message of the client names level 5 whatever stands here
 * @param maxAttackers clans that may register
 * @param maxDefenders clans that may register, those who wait for the consent of the owner included
 * @param flagsPerClan headquarters an attacker may put up
 * @param resurrectionDelay of a fallen attacker, before it goes to the place it has chosen
 * @param bloodAlliances what the clan gets that has kept its castle
 * @param hoursToChoose of the day of the siege, which the lord of the castle may choose from
 */
@Validated
@ConfigurationProperties("l2nx.siege")
public record SiegeSettings(
        @DefaultValue("2") @Positive int weeksBetween,

        @DefaultValue("2h") @NotNull @DurationMin(minutes = 1)
        Duration length,

        @DefaultValue("5") @PositiveOrZero int minClanLevel,
        @DefaultValue("500") @PositiveOrZero int maxAttackers,
        @DefaultValue("500") @PositiveOrZero int maxDefenders,
        @DefaultValue("1") @PositiveOrZero int flagsPerClan,
        @DefaultValue("0s") @NotNull @DurationMin Duration resurrectionDelay,
        @DefaultValue("1") @PositiveOrZero int bloodAlliances,

        @DefaultValue({"16", "20"}) @NotNull List<@Range(max = 23) Integer> hoursToChoose) {}
