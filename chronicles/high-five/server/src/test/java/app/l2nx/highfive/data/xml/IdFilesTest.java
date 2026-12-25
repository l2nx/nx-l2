/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.File;
import org.junit.jupiter.api.Test;

class IdFilesTest {
    @Test
    void add_shouldNameBothFiles_whenTheyHaveTheSameId() {
        final IdFiles ids = new IdFiles();
        ids.add(11_020, new File("zones/town.xml"));
        ids.add(11_021, new File("zones/town.xml"));

        assertThatThrownBy(() -> ids.add(11_020, new File("zones/custom.xml")))
                .hasMessageContaining("11020")
                .hasMessageContaining("town.xml")
                .hasMessageContaining("custom.xml");
    }
}
