/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.highfive.character.CharacterCreationSettings;
import app.l2nx.highfive.character.PlayersPerAddressSettings;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** For beans: a record itself would stay as it was at the start. */
@Configuration(proxyBeanMethods = false)
public class ReloadableSettingBeans {
    @Bean
    Supplier<ListingSettings> listingSettings() {
        return GameSettings.LISTING;
    }

    @Bean
    Supplier<NameSettings> nameSettings() {
        return GameSettings.NAMES;
    }

    @Bean
    Supplier<AccountSettings> accountSettings() {
        return GameSettings.ACCOUNTS;
    }

    @Bean
    Supplier<CharacterCreationSettings> characterCreationSettings() {
        return GameSettings.CHARACTER_CREATION;
    }

    @Bean
    Supplier<PlayersPerAddressSettings> playersPerAddressSettings() {
        return GameSettings.PLAYERS_PER_ADDRESS;
    }
}
