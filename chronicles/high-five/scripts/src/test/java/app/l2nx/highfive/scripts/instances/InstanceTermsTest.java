/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** A template that says when its instance may be entered again says it to nobody unless the script locks it. */
class InstanceTermsTest {
    private static final Path TEMPLATES = Path.of("data/instances");
    private static final Path SCRIPTS = Path.of("../scripts/src/main/java/app/l2nx/highfive/scripts");
    private static final Pattern ID = Pattern.compile("<instance [^>]*\\bid=\"(\\d+)\"");
    private static final Pattern STYLE = Pattern.compile("additionStyle=\"(\\w+)\"");
    private static final Pattern PARENT = Pattern.compile("class \\w+ extends (\\w+)");
    private static final String IDS_OF_TEMPLATES =
            "(?:INSTANCE_?IDS?|TEMPLATE_IDS?\\w*)\\b(?: =|\\.put\\()[^;]*\\b%s\\b[^;]*;";

    private static final Map<String, String> SOURCES = files(SCRIPTS, ".java")
            .collect(Collectors.toMap(
                    file -> file.getFileName().toString().replace(".java", ""),
                    InstanceTermsTest::read,
                    (first, second) -> first + second));

    private record Term(String template, String id, String style) {
        @Override
        public String toString() {
            return template;
        }
    }

    private static final Map<String, Set<Integer>> WITHOUT_A_TERM = Map.of(
            "a reward each time and no term known: Chambers of Delusion, Dark Cloud Mansion, Nornil's Garden",
            Set.of(127, 128, 129, 130, 9, 11),
            "played for a step of a quest, which is taken once",
            Set.of(12, 43, 44, 45, 111, 112, 113, 137, 138, 140, 141, 145, 146, 151, 156, 158),
            "the quest closes the dungeon of the residence for four hours to everybody",
            IntStream.concat(IntStream.rangeClosed(22, 42), IntStream.rangeClosed(80, 109))
                    .boxed()
                    .collect(Collectors.toSet()),
            "opened by an event or by the Olympiad",
            Set.of(147, 148, 149, 150, 3049, 3050),
            "the monsters are all there is to gain",
            Set.of(2, 117));

    @Test
    void templateWithoutATerm_shouldHaveAReason() {
        final Set<Integer> actual = files(TEMPLATES, ".xml")
                .map(InstanceTermsTest::read)
                .filter(template -> !template.contains("<reset "))
                .map(template -> Integer.valueOf(first(ID, template)))
                .collect(Collectors.toSet());

        assertThat(actual)
                .isEqualTo(WITHOUT_A_TERM.values().stream().flatMap(Set::stream).collect(Collectors.toSet()));
    }

    static List<Term> terms() {
        return files(TEMPLATES, ".xml")
                .filter(file -> read(file).contains("<reset "))
                .map(file -> new Term(file.getFileName().toString(), first(ID, read(file)), first(STYLE, read(file))))
                .toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("terms")
    void term_shouldBeSetByTheScriptOfTheInstance(Term term) {
        final Pattern usesTemplate = Pattern.compile(IDS_OF_TEMPLATES.formatted(term.id()));
        final List<String> scripts = SOURCES.values().stream()
                .filter(source -> usesTemplate.matcher(source).find())
                .map(source -> source + parentOf(source))
                .toList();

        assertThat(scripts).as("scripts of template %s", term.id()).isNotEmpty();
        assertThat(scripts).allMatch(source -> locks(source, term.style()));
    }

    /**
     * enterInstance and enterTogether lock only ON_ENTER templates, finishInstance only ON_FINISH ones; the rest lock any
     * style.
     */
    private static boolean locks(String source, String style) {
        return source.contains("Reentries.lockAll(")
                || source.contains("Reentries::lockRunOf")
                || source.contains("Reentries.lockRunOf(")
                || source.contains(".lockAfter(")
                || source.contains("handleReenterTime(")
                || (style.equals("ON_ENTER")
                        && (source.contains("enterInstance(") || source.contains(".enterTogether(")))
                || (style.equals("ON_FINISH") && source.contains(" finishInstance("));
    }

    private static String parentOf(String source) {
        final Matcher parent = PARENT.matcher(source);
        return parent.find() ? SOURCES.getOrDefault(parent.group(1), "") : "";
    }

    private static String first(Pattern pattern, String text) {
        final Matcher matcher = pattern.matcher(text);
        return Optional.of(matcher).filter(Matcher::find).orElseThrow().group(1);
    }

    private static Stream<Path> files(Path root, String extension) {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(file -> file.toString().endsWith(extension)).toList().stream();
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
