/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OpenPageHandlerTest {
    @Test
    void needsNpc_shouldBeFalse() {
        assertThat(new OpenPageHandler().needsNpc()).isFalse();
    }
}
