/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The NPC that gives a player all the buffs of a list the player has made. Which buffs it knows stands in
 * {@code data/SchemeBufferSkills.xml}; it is not in the world until somebody puts it there.
 *
 * @param maxSchemes lists a player may keep
 * @param paymentItem id of what it is paid with
 * @param pricePerBuff the same for every buff, 0 for the price each has in the data
 */
@Validated
@ConfigurationProperties("l2nx.scheme-buffer")
public record SchemeBufferSettings(
        @DefaultValue("4") @PositiveOrZero int maxSchemes,
        @DefaultValue("57") @Positive int paymentItem,
        @DefaultValue("0") @PositiveOrZero int pricePerBuff) {}
