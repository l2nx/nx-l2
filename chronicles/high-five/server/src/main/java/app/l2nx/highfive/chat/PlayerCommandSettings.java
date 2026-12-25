/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Commands of players that the official game does not have.
 *
 * @param online {@code .online} tells how many players are in the game
 * @param experience {@code .expoff} and {@code .expon}: a player gains no experience for a while. While this is off,
 *     nobody's experience is held back
 * @param serverTime {@code /time} tells the time of the server too, and not only that of the game
 */
@Validated
@ConfigurationProperties("l2nx.chat.commands")
public record PlayerCommandSettings(
        @DefaultValue("false") boolean online,
        @DefaultValue("false") boolean experience,
        @DefaultValue("false") boolean serverTime) {}
