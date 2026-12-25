/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import jakarta.validation.constraints.PositiveOrZero;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How the server list of the client shows this server. A game master changes it in play by command.
 *
 * @param types the labels of the server, several at once if needed
 * @param age 15 or 18; any other value shows as none
 * @param brackets whether [] stands before the name
 * @param maxPlayers in the game at once
 * @param gmOnly whether only accounts of game masters may enter
 */
@Validated
@ConfigurationProperties("l2nx.game.listing")
public record ListingSettings(
        @DefaultValue("free") Set<ServerType> types,
        @DefaultValue("0") int age,
        @DefaultValue("false") boolean brackets,
        @DefaultValue("2000") @PositiveOrZero int maxPlayers,
        @DefaultValue("false") boolean gmOnly) {}
