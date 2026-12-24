/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The feature map names the files of this repository a reader starts from. Whoever moves one of them moves its name in
 * the map, and whoever deletes one names what does its work now, or says that nothing does. A path has no number of a
 * line: that one is wrong after the next change.
 */
class FeatureMapPathsTest {
    private static final Path ROOT = Path.of("../../..");
    private static final Path MAP = ROOT.resolve("docs/public/en/feature-map");

    private static final Pattern PATH = Pattern.compile("`nx-l2:([^`]+)`");
    private static final Pattern SIBLINGS = Pattern.compile("\\{([^{}]*)}");

    /** The heads of the pages explain the notation with them. */
    private static final Set<String> EXAMPLES = Set.of("chronicles/high-five/...", "chronicles/high-five/…");

    @Test
    void everyPath_shouldExist() throws IOException {
        try (Stream<Path> pages = Files.list(MAP)) {
            final List<String> named =
                    pages.flatMap(FeatureMapPathsTest::pathsOf).toList();

            assertThat(named).hasSizeGreaterThan(500);
            assertThat(named)
                    .as("paths in docs/public/en/feature-map without a file")
                    .allSatisfy(path -> assertThat(ROOT.resolve(path)).exists());
        }
    }

    private static Stream<String> pathsOf(Path page) {
        try {
            return PATH.matcher(Files.readString(page))
                    .results()
                    .map(MatchResult::group)
                    .map(quoted -> quoted.substring("`nx-l2:".length(), quoted.length() - 1))
                    .filter(path -> !EXAMPLES.contains(path))
                    .flatMap(FeatureMapPathsTest::siblings)
                    .map(FeatureMapPathsTest::file);
        } catch (IOException e) {
            throw new IllegalStateException(page + " is not read", e);
        }
    }

    /** {@code a/{B,C}.java} names two files. */
    private static Stream<String> siblings(String path) {
        final Matcher group = SIBLINGS.matcher(path);
        if (!group.find()) {
            return Stream.of(path);
        }
        final String before = path.substring(0, group.start());
        final String after = path.substring(group.end());
        return Stream.of(group.group(1).split(",")).flatMap(name -> siblings(before + name.strip() + after));
    }

    /** Of a wildcard only the folder it is in. */
    private static String file(String path) {
        final int wildcard = path.indexOf('*');
        return wildcard < 0 ? path : path.substring(0, path.lastIndexOf('/', wildcard));
    }
}
