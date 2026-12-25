/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A private store or a workshop stays open after its player has left.
 *
 * @param stores whether a store that sells or buys can
 * @param workshops whether a workshop can
 * @param command whether {@code .offline} leaves the game with an open store
 * @param inPeaceZonesOnly whether only in towns and other zones of peace
 * @param invulnerable whether nothing hurts the player who has left
 * @param gainsFame whether who has left goes on gaining fame where it is given
 * @param restored whether the stores are back after a restart of the server
 * @param restoredFor so long after the player has left, 0 for ever
 * @param endsWhenDone whether the player leaves the game when everything is sold or bought
 * @param endsAtLogin whether the player leaves the game when another character of the account enters
 * @param look how others know the player
 */
@Validated
@ConfigurationProperties("l2nx.trade.offline")
public record OfflineTradeSettings(
        @DefaultValue("false") boolean stores,
        @DefaultValue("false") boolean workshops,
        @DefaultValue("true") boolean command,
        @DefaultValue("true") boolean inPeaceZonesOnly,
        @DefaultValue("true") boolean invulnerable,
        @DefaultValue("true") boolean gainsFame,
        @DefaultValue("true") boolean restored,
        @DefaultValue("0s") @NotNull @DurationMin Duration restoredFor,
        @DefaultValue("true") boolean endsWhenDone,
        @DefaultValue("false") boolean endsAtLogin,
        @NestedConfigurationProperty @DefaultValue OfflineLook look) {}
