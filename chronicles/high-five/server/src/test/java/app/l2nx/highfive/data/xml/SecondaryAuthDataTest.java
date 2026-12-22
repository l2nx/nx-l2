/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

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
        void parseDocument_shouldRestoreTheDefaults_whenTheFileDropsTheSettings() throws Exception {
            data.parseDocument(document("<list><enabled>true</enabled><maxAttempts>3</maxAttempts></list>"), FILE);

            data.parseDocument(document("<list/>"), FILE);

            assertThat(data.isEnabled()).isFalse();
            assertThat(data.getMaxAttempts()).isEqualTo(5);
        }

        @Test
        void parseDocument_shouldKeepTheDefault_whenNoAttemptIsAllowed() throws Exception {
            data.parseDocument(document("<list><maxAttempts>0</maxAttempts></list>"), FILE);

            assertThat(data.getMaxAttempts()).isEqualTo(5);
        }
    }

    private static Document document(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
}
