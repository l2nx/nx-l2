/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/** Loaders only log schema errors and load the rest of the file. */
class StaticDataSchemaTest {
    @Test
    void everyFileOfTheDatapack_shouldFollowItsSchema() throws Exception {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setValidating(true);
        factory.setAttribute(
                "http://java.sun.com/xml/jaxp/properties/schemaLanguage", XMLConstants.W3C_XML_SCHEMA_NS_URI);
        final DocumentBuilder builder = factory.newDocumentBuilder();
        final List<String> errors = new ArrayList<>();

        final List<Path> files = datapackFiles();
        for (Path file : files) {
            builder.setErrorHandler(new DefaultHandler() {
                @Override
                public void error(SAXParseException e) {
                    errors.add(file + ":" + e.getLineNumber() + " " + e.getMessage());
                }
            });
            builder.parse(file.toFile());
        }

        assertThat(errors).isEmpty();
        assertThat(files).hasSizeGreaterThan(2_000);
    }

    private static List<Path> datapackFiles() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("data"))) {
            return files.filter(file -> file.toString().endsWith(".xml")).toList();
        }
    }
}
