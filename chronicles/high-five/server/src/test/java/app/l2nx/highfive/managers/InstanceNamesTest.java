/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Document;

class InstanceNamesTest {
    @Nested
    class ChamberOfDelusion {
        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
            "127, Delusion Chamber (Eastern Seal)",
            "128, Delusion Chamber (Western Seal)",
            "129, Delusion Chamber (Southern Seal)",
            "130, Delusion Chamber (Northern Seal)"
        })
        void chamberOfDelusion_shouldBeNamedAfterItsSeal(int id, String expected) throws Exception {
            assertThat(nameOf(id)).isEqualTo(expected);
        }
    }

    private static String nameOf(int id) throws Exception {
        final Document names =
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("data/InstanceNames.xml"));
        return XPathFactory.newInstance().newXPath().evaluate("/list/instance[@id='%d']/@name".formatted(id), names);
    }
}
