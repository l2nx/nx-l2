/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The tutorial of new characters.
 *
 * @param skipped whether they begin without it
 */
@Validated
@ConfigurationProperties("l2nx.tutorial")
public record TutorialSettings(@DefaultValue("false") boolean skipped) {}
