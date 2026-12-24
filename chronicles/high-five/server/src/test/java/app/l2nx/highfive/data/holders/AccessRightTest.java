/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.holders;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.util.StatSet;
import org.junit.jupiter.api.Test;

class AccessRightTest {
    @Test
    void description_shouldBeMissing_whenTheCommandHasNone() {
        final StatSet command = new StatSet();
        command.set("command", "kick");

        assertThat(new AccessRight(command).getDescription()).isNull();
    }
}
