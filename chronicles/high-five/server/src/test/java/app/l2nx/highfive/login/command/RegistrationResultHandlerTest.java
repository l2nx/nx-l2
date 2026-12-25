/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.login.system.ServerListing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The listing reads ServerConfig statics other tests write.
@ResourceLock("GeneralConfig")
@ResourceLock("ServerConfig")
class RegistrationResultHandlerTest {
    private static final RegistrationResult RESULT = RegistrationResult.builder()
            .serverId(3)
            .serverName("Bartz")
            .hexId("1f")
            .build();

    private final ServerListing listing = new ServerListing(GameSettings.LISTING);
    private final RegistrationResultHandler handler = new RegistrationResultHandler(listing);

    @Test
    void handle_shouldSaveTheHexIdAndTheServerName() {
        // saveHexid writes config/hexid.txt into the working directory, the datapack.
        try (MockedStatic<ServerConfig> config = mockStatic(ServerConfig.class)) {
            handler.handle(RESULT);

            config.verify(() -> ServerConfig.saveHexid(3, "1f"));
        }

        assertThat(listing.getServerName()).isEqualTo("Bartz");
    }
}
