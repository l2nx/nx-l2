/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Auctions of items, held by an NPC.
 *
 * @param enabled whether they are held; one that begins needs a restart
 * @param keptFor so long after its beginning one that is over can be looked at
 * @param longerPerBid so much longer it lasts when another player bids after the last of the usual extensions, 0 for no more
 */
@Validated
@ConfigurationProperties("l2nx.item-auction")
public record ItemAuctionSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("14d") @NotNull @DurationMin Duration keptFor,
        @DefaultValue("0s") @NotNull @DurationMin Duration longerPerBid) {}
