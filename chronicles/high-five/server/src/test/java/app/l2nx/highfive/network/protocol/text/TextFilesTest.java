/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TextFilesTest {
    @TempDir
    private Path folder;

    @BeforeEach
    void writeTexts() throws IOException {
        Files.writeString(folder.resolve("server_en.properties"), "A=You can't use $s1.\nB=Only English\n");
        Files.writeString(folder.resolve("server_ru.properties"), "A=Нельзя использовать $s1.\n");
        Files.writeString(folder.resolve("other_en.properties"), "A=Another\n");
    }

    @ParameterizedTest(name = "{0} {1} in {2}")
    @CsvSource({
        "server, A, en, You can't use $s1.",
        "server, A, ru, Нельзя использовать $s1.",
        "server, B, ru, Only English",
        "server, A, pl, You can't use $s1.",
        "server, C, en, C",
        "other, A, ru, Another",
        "none, A, en, A"
    })
    void template_shouldBeTheOneOfTheLanguage_elseTheEnglishOne(
            String bundle, String key, String language, String expected) {
        assertThat(loaded().template(bundle, key, language)).isEqualTo(expected);
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    void template_shouldNotFollowTheLanguageOfTheMachine() {
        final Locale machine = Locale.getDefault();
        Locale.setDefault(Locale.of("ru"));
        try {
            assertThat(loaded().template("server", "A", "uk")).isEqualTo("You can't use $s1.");
        } finally {
            Locale.setDefault(machine);
        }
    }

    @Test
    void template_shouldNotReadTheFilesAgain() throws IOException {
        final TextFiles files = loaded();
        Files.delete(folder.resolve("server_ru.properties"));

        assertThat(files.template("server", "A", "ru")).isEqualTo("Нельзя использовать $s1.");
    }

    @Test
    void read_shouldNameTheFile_whenItIsBroken() throws IOException {
        Files.writeString(folder.resolve("server_uk.properties"), "A=\\u12G4\n");

        assertThatThrownBy(() -> TextFiles.read(folder)).hasMessageContaining("server_uk.properties");
    }

    private TextFiles loaded() {
        final TextFiles files = new TextFiles();
        files.swap(TextFiles.read(folder));
        return files;
    }
}
