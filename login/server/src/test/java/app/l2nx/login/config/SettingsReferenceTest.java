/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.config;

import app.l2nx.boot.settings.SettingsReference;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SettingsReferenceTest {
    private static final Path PAGE = Path.of("../../docs/public/en/settings-login.md");

    private static final Path SHIPPED = Path.of("../boot/src/main/resources/application.yaml");

    private static final String HEAD = """
            ---
            title: Settings of the login server
            description: Every setting of the nx-l2 login server under l2nx, its default and what it does.
            ---

            All settings of the login server that stand in `config/application.yaml`; where else one can be set, and what a mistake
            does, is told in [operations](/core/operations/#configuration). Whoever sets nothing gets the defaults.

            Each group has the beginning of the names as its title. A time has its unit, such as `500ms`, `30s`, `5m`, `6h` or `7d`.
            A list is written with commas or as a list of YAML.
            """;

    @Test
    void page_shouldHoldEverySetting() throws Exception {
        SettingsReference.check(PAGE, HEAD, SHIPPED, _ -> false);
    }
}
