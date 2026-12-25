/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * For whoever works on the server, never for one with players.
 *
 * @param logLoadTimes how long each part of the start has taken
 * @param withoutQuests no script is loaded, the sieges of clan halls among them
 * @param withoutSpawns no NPC appears
 * @param logQuests each quest as it is loaded
 * @param logScripts each script as it is loaded
 */
@ConfigurationProperties("l2nx.development")
public record DevelopmentSettings(
        @DefaultValue("false") boolean logLoadTimes,
        @DefaultValue("false") boolean withoutQuests,
        @DefaultValue("false") boolean withoutSpawns,
        @DefaultValue("false") boolean logQuests,
        @DefaultValue("false") boolean logScripts) {}
