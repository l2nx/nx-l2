/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

class SecondaryAuthDataTest {
    private static final File FILE = new File("SecondaryAuth.xml");

    private final SecondaryAuthData data = new SecondaryAuthData();

    @Nested
    class ParseDocument {
        @Test
        void parseDocument_shouldRefuse_whenNoAttemptIsAllowed() throws Exception {
            final Document none = document("<list><maxAttempts>0</maxAttempts></list>");

            assertThatThrownBy(() -> data.parseDocument(none, FILE)).hasMessageContaining("maxAttempts is 0");
        }
    }

    private static Document document(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
}
