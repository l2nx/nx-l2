/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * How many players may come from one address, 0 for no limit.
 *
 * @param inGame in the game
 * @param olympiad registered for the Olympiad
 * @param event registered for one event
 * @param offlinePlay hunting on without their players
 * @param offlinePlayPremium instead of {@code offlinePlay} for a premium player
 * @param countOfflineTraders whether a store that goes on without its player keeps the place
 * @param allowlist addresses that may have more
 */
@Validated
@ConfigurationProperties("l2nx.players-per-address")
public record PlayersPerAddressSettings(
        @DefaultValue("0") @PositiveOrZero int inGame,
        @DefaultValue("0") @PositiveOrZero int olympiad,
        @DefaultValue("0") @PositiveOrZero int event,
        @DefaultValue("0") @PositiveOrZero int offlinePlay,
        @DefaultValue("0") @PositiveOrZero int offlinePlayPremium,
        @DefaultValue("false") boolean countOfflineTraders,
        @DefaultValue("127.0.0.1") List<AddressAllowance> allowlist) {
    public int limit(String address, int most) {
        for (AddressAllowance allowed : allowlist) {
            if (allowed.address().equals(address)) {
                return allowed.limit(most);
            }
        }
        return most;
    }
}
