/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What players say to each other.
 *
 * @param minLevel the lowest level that may speak in the general channel and shout; 0 for everybody. Trade takes level 20
 * @param shout whom a shout reaches
 * @param trade whom the trade channel reaches
 * @param wordFilter the words of {@code config/chatfilter.txt} are replaced in what is said
 */
@Validated
@ConfigurationProperties("l2nx.chat")
public record ChatSettings(
        @DefaultValue("0") @PositiveOrZero int minLevel,
        @DefaultValue("region") @NotNull Reach shout,
        @DefaultValue("region") @NotNull Reach trade,
        @DefaultValue WordFilter wordFilter) {
    public enum Reach {
        /** Who is in the same region of the map. */
        REGION,
        /** Everybody in the game. */
        SERVER,
        /** As {@link #REGION}, but only game masters may speak. */
        GAME_MASTERS_ONLY,
        /** The channel is closed, to game masters as well. */
        NOBODY
    }

    /**
     * @param enabled whether it is done
     * @param replacement what stands there instead
     */
    public record WordFilter(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("^_^") @NotNull String replacement) {}
}
