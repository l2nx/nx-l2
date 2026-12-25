/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.karma;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What a player with karma may do.
 *
 * @param attackableInPeace whether others can attack such a player in a peace zone, and such a player one who has a flag
 * @param usesGatekeepers whether gatekeepers teleport such a player
 * @param teleports whether skills and items do
 * @param shops whether merchants and fishermen serve such a player
 * @param trades whether such a player trades with others and with a pet
 * @param usesWarehouses whether warehouses and the freight are open
 */
@Validated
@ConfigurationProperties("l2nx.karma")
public record KarmaSettings(
        @DefaultValue("false") boolean attackableInPeace,
        @DefaultValue("false") boolean usesGatekeepers,
        @DefaultValue("true") boolean teleports,
        @DefaultValue("true") boolean shops,
        @DefaultValue("true") boolean trades,
        @DefaultValue("true") boolean usesWarehouses) {}
