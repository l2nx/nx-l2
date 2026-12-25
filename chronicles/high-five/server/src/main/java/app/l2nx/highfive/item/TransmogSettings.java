/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import jakarta.validation.constraints.PositiveOrZero;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * An NPC gives a weapon or a piece of armor the looks of another one the player has once had.
 *
 * @param enabled whether it does, and whether items show the looks they were given
 * @param sharedInAccount whether the looks one character has collected are there for all of its account
 * @param givePrice in Adena, for new looks
 * @param removePrice in Adena, for the own looks of the item again
 * @param neverItems ids of items whose looks nobody collects
 */
@Validated
@ConfigurationProperties("l2nx.item.transmog")
public record TransmogSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("false") boolean sharedInAccount,
        @DefaultValue("0") @PositiveOrZero int givePrice,
        @DefaultValue("0") @PositiveOrZero int removePrice,
        @DefaultValue Set<Integer> neverItems) {}
