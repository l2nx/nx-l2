/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Pets and servitors.
 *
 * @param effectsKept whether their effects are still on them when they are called again
 * @param servitorReturns whether a servitor that was out at a logout stands beside its master after the next login
 * @param petReturns the same for a pet
 */
@Validated
@ConfigurationProperties("l2nx.summon")
public record SummonSettings(
        @DefaultValue("true") boolean effectsKept,
        @DefaultValue("true") boolean servitorReturns,
        @DefaultValue("true") boolean petReturns) {}
