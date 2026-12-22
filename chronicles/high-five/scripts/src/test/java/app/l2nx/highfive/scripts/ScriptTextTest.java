/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ScriptTextTest {
    @Test
    void scripts_shouldHaveATextForEveryKey_andNoOther() throws IOException {
        final Properties english = new Properties();
        try (Reader file = Files.newBufferedReader(Path.of("data/lang/scripts_en.properties"))) {
            english.load(file);
        }

        assertThat(english.stringPropertyNames())
                .containsExactlyInAnyOrderElementsOf(
                        Stream.of(ScriptText.values()).map(Enum::name).toList());
    }
}
