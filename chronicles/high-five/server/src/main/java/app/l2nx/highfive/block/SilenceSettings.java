/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.block;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The mode in which a player gets no whispers.
 *
 * @param admitsAnswers whether those may answer the player has written to in this mode
 */
@Validated
@ConfigurationProperties("l2nx.silence")
public record SilenceSettings(@DefaultValue("false") boolean admitsAnswers) {}
