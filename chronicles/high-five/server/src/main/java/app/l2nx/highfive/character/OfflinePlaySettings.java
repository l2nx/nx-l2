/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.trade.OfflineLook;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A character goes on hunting by itself after its player has left: {@code .offlineplay}. Needs {@code l2nx.autoplay}.
 *
 * @param enabled whether it can
 * @param restored whether it is back after a restart of the server
 * @param premiumOnly whether only premium accounts may; needs the premium system
 * @param endsAtDeath whether it leaves the game when it dies
 * @param endsAtLogin whether it leaves the game when another character of the account enters
 * @param greeting a line for who enters the game, nothing for none
 * @param look how others know it
 */
@Validated
@ConfigurationProperties("l2nx.character.offline-play")
public record OfflinePlaySettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("true") boolean restored,
        @DefaultValue("false") boolean premiumOnly,
        @DefaultValue("true") boolean endsAtDeath,
        @DefaultValue("false") boolean endsAtLogin,
        String greeting,
        @NestedConfigurationProperty @DefaultValue OfflineLook look) {
    public OfflinePlaySettings {
        greeting = StringUtils.trimToNull(greeting);
    }
}
