/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Quests.
 *
 * @param forgetsUnknown whether a character loses what it has of quests that this server does not know, when it enters the game
 */
@Validated
@ConfigurationProperties("l2nx.quest")
public record QuestSettings(@DefaultValue("false") boolean forgetsUnknown) {}
