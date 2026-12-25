/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What lies in a folder {@code custom} is beside the official game: a repair of something official belongs into its own file. */
class CustomFoldersOfTheDatapackTest {
    private static final Path DATA = Path.of("data");
    private static final Predicate<Path> CUSTOM =
            file -> file.getParent().getFileName().toString().equals("custom");

    @ParameterizedTest(name = "{0}")
    @CsvSource({"stats/items, item", "stats/npcs, npc", "stats/skills, skill"})
    void custom_shouldReplaceNothingOfTheOfficialGame(Path folder, String element) {
        final Pattern id = Pattern.compile("<" + element + "\\s[^>]*?\\bid=\"(\\d+)\"");

        assertThat(ids(folder, id, CUSTOM)).isNotEmpty().doesNotContainAnyElementsOf(ids(folder, id, CUSTOM.negate()));
    }

    /** Their id is the name of the file. */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"multisell", "buylists"})
    void customLists_shouldReplaceNoneOfTheOfficialGame(Path folder) {
        final Set<Integer> official = lists(folder, CUSTOM.negate());

        assertThat(official).isNotEmpty();
        assertThat(lists(folder, CUSTOM)).doesNotContainAnyElementsOf(official);
    }

    private static Set<Integer> ids(Path folder, Pattern id, Predicate<Path> which) {
        return files(folder, which)
                .flatMap(file -> id.matcher(read(file)).results().map(CustomFoldersOfTheDatapackTest::idOf))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Integer idOf(MatchResult element) {
        return Integer.valueOf(element.group(1));
    }

    private static Set<Integer> lists(Path folder, Predicate<Path> which) {
        return files(folder, which)
                .map(file -> Integer.valueOf(file.getFileName().toString().replace(".xml", "")))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Stream<Path> files(Path folder, Predicate<Path> which) {
        try (Stream<Path> files = Files.walk(DATA.resolve(folder))) {
            return files.filter(file -> file.toString().endsWith(".xml")).filter(which).toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
