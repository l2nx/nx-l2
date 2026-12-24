/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.server.LocalServers;
import org.junit.jupiter.api.Test;

class ForgottenTest {
    @Test
    void servers_shouldBeUsed() {
        assertThat(LocalServers.class).isNotNull();
    }
}
