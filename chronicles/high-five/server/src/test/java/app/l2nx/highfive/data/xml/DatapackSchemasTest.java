/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** What no start reads with the default settings is checked here too: events of other days, other augmentations. */
class DatapackSchemasTest {
    private static final Pattern SCHEMA = Pattern.compile("noNamespaceSchemaLocation=\"([^\"]+)\"");

    private record Kind(String schema, Path file) {
        @Override
        public String toString() {
            return schema + ", " + file.getFileName();
        }
    }

    @Test
    void everyFile_shouldFollowItsSchema() throws IOException {
        final List<Path> files = files();

        assertThat(files).hasSizeGreaterThan(2_000);
        IXmlReader.parseAll(files.stream().map(Path::toFile).toList(), 4, IXmlReader::parseXml, (_, _) -> {});
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kinds")
    void brokenFile_shouldBeRefused_withItsNameAndTheLine(Kind kind, @TempDir Path folder) throws IOException {
        final String content = Files.readString(kind.file());
        final int end = content.lastIndexOf("</");
        assertThat(end).isPositive();

        final File unknown =
                copy(kind, content.substring(0, end) + "<nobodyReadsMe/>" + content.substring(end), folder);
        assertThatThrownBy(() -> IXmlReader.parseXml(unknown)).hasMessageContaining(unknown.getName() + ", line ");

        final File cut = copy(kind, content.substring(0, end), folder);
        assertThatThrownBy(() -> IXmlReader.parseXml(cut)).hasMessageContaining(cut.getName() + ", line ");
    }

    private static File copy(Kind kind, String content, Path folder) throws IOException {
        final String schema =
                kind.file().resolveSibling(kind.schema()).toUri().normalize().toString();
        return Files.writeString(folder.resolve(kind.file().getFileName()), content.replace(kind.schema(), schema))
                .toFile();
    }

    /** One file for each schema. */
    private static Stream<Kind> kinds() throws IOException {
        final Map<String, Kind> kinds = new TreeMap<>();
        for (Path file : files()) {
            final Matcher schema = SCHEMA.matcher(Files.readString(file));
            assertThat(schema.find()).as("%s names no schema", file).isTrue();
            kinds.putIfAbsent(Path.of(schema.group(1)).getFileName().toString(), new Kind(schema.group(1), file));
        }
        return kinds.values().stream();
    }

    private static List<Path> files() throws IOException {
        try (Stream<Path> data = Files.walk(Path.of("data"));
                Stream<Path> config = Files.walk(Path.of("config"))) {
            return Stream.concat(data, config)
                    .filter(file -> file.toString().endsWith(".xml"))
                    .toList();
        }
    }
}
