/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a player reads first.
 *
 * @param enabled whether {@code data/html/servnews.htm} opens for everybody who enters the game, unless its clan has a notice
 */
@Validated
@ConfigurationProperties("l2nx.entry-news")
public record EntryNewsSettings(@DefaultValue("false") boolean enabled) {}
