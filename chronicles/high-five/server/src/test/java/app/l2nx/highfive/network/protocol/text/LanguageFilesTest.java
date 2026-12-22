/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.text;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.message.ServerText;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What the server ships in {@code data/lang}. */
class LanguageFilesTest {
    private static final Pattern PARAMETER = Pattern.compile("\\$s\\d+");

    @ParameterizedTest(name = "{0} in {1}")
    @CsvSource({
        "server, ru",
        "scripts, ru",
        "scripts, uk",
        "scripts, es",
        "server, uk",
        "server, es",
        "p557, ru",
        "p557, uk",
        "p557, es"
    })
    void language_shouldHaveTheTextsAndTheParametersOfTheEnglishFile(String bundle, String language)
            throws IOException {
        assertThat(parameters(bundle, language)).isEqualTo(parameters(bundle, "en"));
    }

    @Test
    void server_shouldHaveATextForEveryKey_andNoOther() throws IOException {
        assertThat(parameters("server", "en"))
                .containsOnlyKeys(Stream.of(ServerText.values()).map(Enum::name).toArray(String[]::new));
    }

    private static Map<String, List<String>> parameters(String bundle, String language) throws IOException {
        final Properties texts = new Properties();
        try (Reader file = Files.newBufferedReader(Path.of("data/lang", bundle + "_" + language + ".properties"))) {
            texts.load(file);
        }
        final Map<String, List<String>> parameters = new TreeMap<>();
        texts.forEach((key, text) -> {
            assertThat((String) text).as("%s in %s", key, language).isNotBlank();
            parameters.put(
                    (String) key,
                    PARAMETER
                            .matcher((String) text)
                            .results()
                            .map(MatchResult::group)
                            .sorted()
                            .toList());
        });
        return parameters;
    }
}
