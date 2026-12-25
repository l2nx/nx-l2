/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MovedSettingsTest {
    private final MovedSettings settings =
            MovedSettings.read(getClass().getClassLoader(), "moved-settings-of-the-test.txt");

    @TempDir
    Path folder;

    @Test
    void check_shouldPass_whenNoOldFileIsThere() throws IOException {
        Files.writeString(folder.resolve("Other.ini"), "Port = 1");

        assertThatCode(() -> settings.check(folder, Set.of())).doesNotThrowAnyException();
    }

    @Test
    void check_shouldListWhatTheOwnerHasChanged_underItsNewName() throws IOException {
        Files.writeString(
                folder.resolve("Trial.ini"),
                "# text\nPort = 8888\nOpen = TRUE \nWords = [a-z]'s\nExtra = \nSizes = 5x6\nGone = 1\n");

        final MovedFileException actual =
                catchThrowableOfType(MovedFileException.class, () -> settings.check(folder, Set.of()));

        assertThat(actual.getFiles().values())
                .singleElement()
                .asList()
                .containsExactly(
                        "l2nx.trial.port: 8888",
                        "l2nx.trial.words: '[a-z]''s'",
                        "l2nx.trial.sizes: 5x6 (was Sizes, written today like: 1, 3)");
        assertThat(new MovedFileFailureAnalyzer().analyze(actual, actual).getDescription())
                .contains("Trial.ini differs from what we shipped:")
                .contains("    l2nx.trial.port: 8888");
    }

    /** The old file writes a line break as {@code \n}, and so does the table. */
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "'Letter = Dear all,\\n\\nthe owner', ''",
        "'Letter = Dear \"all\",\\nhim', 'l2nx.trial.letter: \"Dear \\\"all\\\",\\nhim\"'"
    })
    void check_shouldReadATextOfSeveralLines(String line, String expected) throws IOException {
        Files.writeString(folder.resolve("Trial.ini"), line + "\n");

        final MovedFileException actual =
                catchThrowableOfType(MovedFileException.class, () -> settings.check(folder, Set.of()));

        assertThat(actual.getFiles().values())
                .singleElement()
                .asList()
                .containsExactlyElementsOf(expected.isEmpty() ? List.of() : List.of(expected));
    }

    @Test
    void check_shouldAlsoRefuseAFileWithNothingChanged() throws IOException {
        Files.writeString(folder.resolve("Trial.ini"), "Port = 7777");

        final MovedFileException actual =
                catchThrowableOfType(MovedFileException.class, () -> settings.check(folder, Set.of()));

        assertThat(new MovedFileFailureAnalyzer().analyze(actual, actual).getDescription())
                .contains("Trial.ini holds only the values we shipped.");
    }

    @Test
    void check_shouldLetAFileStay_ofWhichTheMovedSettingsAreGone() throws IOException {
        Files.writeString(folder.resolve("Trial.ini"), "Gone = 1");

        assertThatCode(() -> settings.check(folder, Set.of("Trial.ini"))).doesNotThrowAnyException();
    }

    @Test
    void check_shouldNameEveryMovedSetting_thatStillStandsInAFileThatIsReadOn() throws IOException {
        Files.writeString(folder.resolve("Trial.ini"), "Port = 8888\nOpen = True\nGone = 1");

        final MovedFileException actual =
                catchThrowableOfType(MovedFileException.class, () -> settings.check(folder, Set.of("Trial.ini")));

        assertThat(actual.getFiles()).isEmpty();
        assertThat(actual.getLines().values())
                .singleElement()
                .asList()
                .containsExactly("l2nx.trial.port: 8888", "Open: as we shipped it, only delete the line");
        assertThat(new MovedFileFailureAnalyzer().analyze(actual, actual).getDescription())
                .contains("Trial.ini is read on, but not these lines of it:")
                .contains("    l2nx.trial.port: 8888");
    }

    /** Else a server would change its rules without a word to its owner. */
    @ParameterizedTest
    @ValueSource(strings = {"Most = 300\nLeast = 1", "Least = 1"})
    void check_shouldTellThatADefaultIsAnotherOneNow(String content) throws IOException {
        Files.writeString(folder.resolve("Mind.ini"), content);

        final MovedFileException actual =
                catchThrowableOfType(MovedFileException.class, () -> settings.check(folder, Set.of()));

        assertThat(actual.getFiles().values())
                .singleElement()
                .asList()
                .containsExactly(
                        "l2nx.trial.most was 300, is 99 now; to keep the old value write l2nx.trial.most: 300");
    }

    @Test
    void check_shouldOnlyListTheValueOfTheOwner_whenItIsNeitherDefault() throws IOException {
        Files.writeString(folder.resolve("Mind.ini"), "Most = 500");

        final MovedFileException actual =
                catchThrowableOfType(MovedFileException.class, () -> settings.check(folder, Set.of("Mind.ini")));

        assertThat(actual.getLines().values()).singleElement().asList().containsExactly("l2nx.trial.most: 500");
    }
}
