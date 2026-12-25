/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.penalty;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The penalty for equipment of a grade the player has not learnt to use.
 *
 * @param enabled whether there is any
 */
@Validated
@ConfigurationProperties("l2nx.grade-penalty")
public record GradePenaltySettings(@DefaultValue("true") boolean enabled) {}
