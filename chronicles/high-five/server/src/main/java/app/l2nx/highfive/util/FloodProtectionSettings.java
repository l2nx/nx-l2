/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How long a client waits at least before it does the same again, 0 for no limit. What comes sooner is refused; game
 * masters are not held back. Counted in ticks of 100 ms, a part of one as a whole.
 *
 * @param rollDice a throw of the dice
 * @param summonByItem a pet or a mount called by an item
 * @param heroVoice a line of a hero to everybody
 * @param globalChat the shout and trade chat when it reaches everybody online
 * @param subclass a change of the subclass
 * @param dropItem an item laid on the ground
 * @param followLink a link of a dialog or of the community board
 * @param multisell a list of a multisell
 * @param transaction whatever else moves items or adena
 * @param craft an item made by a recipe
 * @param characterSelect a character that enters the game
 * @param itemAuction a look at the item auction
 * @param playerAction a click on an object, an attack, a skill to learn or to enchant
 */
@Validated
@ConfigurationProperties("l2nx.flood-protection")
public record FloodProtectionSettings(
        @DefaultValue("4200ms") @NotNull Duration rollDice,
        @DefaultValue("1600ms") @NotNull Duration summonByItem,
        @DefaultValue("10000ms") @NotNull Duration heroVoice,
        @DefaultValue("500ms") @NotNull Duration globalChat,
        @DefaultValue("2000ms") @NotNull Duration subclass,
        @DefaultValue("1000ms") @NotNull Duration dropItem,
        @DefaultValue("300ms") @NotNull Duration followLink,
        @DefaultValue("1000ms") @NotNull Duration multisell,
        @DefaultValue("1000ms") @NotNull Duration transaction,
        @DefaultValue("300ms") @NotNull Duration craft,
        @DefaultValue("3000ms") @NotNull Duration characterSelect,
        @DefaultValue("900ms") @NotNull Duration itemAuction,
        @DefaultValue("100ms") @NotNull Duration playerAction) {}
