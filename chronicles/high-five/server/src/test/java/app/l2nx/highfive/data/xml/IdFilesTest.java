/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.File;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IdFilesTest {
    private final IdFiles ids = new IdFiles();

    @Nested
    class Add {
        @Test
        void add_shouldNameBothFiles_whenTheyHaveTheSameId() {
            ids.add(11_020, new File("zones/town.xml"));
            ids.add(11_021, new File("zones/town.xml"));

            assertThatThrownBy(() -> ids.add(11_020, new File("zones/custom/town.xml")))
                    .hasMessageContaining("11020")
                    .hasMessageContaining(new File("zones/town.xml").getPath())
                    .hasMessageContaining(new File("zones/custom/town.xml").getPath());
        }
    }

    @Nested
    class AddOrReplace {
        @Test
        void addOrReplace_shouldLetTheFileOfTheOperatorTakeThePlace() {
            assertThat(ids.addOrReplace(57, new File("items/00000-00099.xml"))).isFalse();
            assertThat(ids.addOrReplace(57, new File("items/custom/adena.xml"))).isTrue();
            assertThat(ids.addOrReplace(58, new File("items/custom/adena.xml"))).isFalse();
        }

        @Test
        void addOrReplace_shouldLookBelowDataOnly_whenTheServerLiesInAFolderOfThatName() {
            ids.addOrReplace(57, new File("/srv/custom/data/stats/items/00000-00099.xml"));

            assertThat(ids.addOrReplace(57, new File("/srv/custom/data/stats/items/custom/adena.xml")))
                    .isTrue();
        }

        @ParameterizedTest(name = "{0} and {1}")
        @CsvSource({
            "items/00000-00099.xml, items/00100-00199.xml",
            "items/00000-00099.xml, items/00000-00099.xml",
            "items/custom/one.xml, items/custom/two.xml"
        })
        void addOrReplace_shouldRefuseTwice_withinTheServerAndWithinTheFilesOfTheOperator(File first, File second) {
            ids.addOrReplace(57, first);

            assertThatThrownBy(() -> ids.addOrReplace(57, second))
                    .hasMessageContaining(first.getPath())
                    .hasMessageContaining(second.getPath());
        }
    }
}
