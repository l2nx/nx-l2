/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.server.LocalServers;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The build of CI leaves the tests with real servers out: one without a lane would run nowhere but on a machine of a developer. */
class ServerLanesTest {
    private static final Path SOURCES = Path.of("src", "test", "java");
    private static final Path WORKFLOW = Path.of("..", "..", "..", ".github", "workflows", "ci.yml");
    private static final Pattern LANES = Pattern.compile("(?m)^ +lane: \\[(.+)]$");
    private static final Pattern LANE = Pattern.compile("@Tag\\(\"servers-([a-z-]+)\"\\)");
    /** Plays its rounds in jobs of its own. */
    private static final String CRASH = "@Tag(\"crash-";

    @Test
    void everyTestWithServers_shouldHaveOneLane() throws IOException {
        for (Path test : testsWithServers()) {
            final String source = Files.readString(test);
            assertThat(source)
                    .as("%s is told apart from the tests of the build", test)
                    .contains("@Tag(\"servers\")");
            assertThat(LANE.matcher(source).results()).as("lanes of %s", test).hasSize(1);
        }
    }

    @Test
    void workflow_shouldHaveAJobForEachLane() throws IOException {
        final Set<String> tested = new TreeSet<>();
        for (Path test : testsWithServers()) {
            LANE.matcher(Files.readString(test))
                    .results()
                    .map(lane -> lane.group(1))
                    .forEach(tested::add);
        }

        final List<String> jobs = LANES.matcher(Files.readString(WORKFLOW))
                .results()
                .flatMap(line -> Stream.of(line.group(1).split(", ")))
                .toList();

        assertThat(jobs).isNotEmpty().containsExactlyInAnyOrderElementsOf(tested);
    }

    /** Also those that have them from a class they extend. */
    private static List<Path> testsWithServers() throws IOException {
        final List<Path> sources;
        try (Stream<Path> files = Files.walk(SOURCES)) {
            sources = files.filter(file -> file.toString().endsWith(".java")).toList();
        }
        final Set<String> withServers = new TreeSet<>(Set.of(LocalServers.class.getSimpleName()));
        int known;
        do {
            known = withServers.size();
            final Pattern uses = Pattern.compile(
                    withServers.stream().map(Pattern::quote).collect(Collectors.joining("|", "\\b(?:", ")\\b")));
            for (Path source : sources) {
                final String text = Files.readString(source);
                if (text.contains("abstract class ") && uses.matcher(text).find()) {
                    withServers.add(source.getFileName().toString().replace(".java", ""));
                }
            }
        } while (withServers.size() > known);
        final Pattern uses = Pattern.compile(
                withServers.stream().map(Pattern::quote).collect(Collectors.joining("|", "\\b(?:", ")\\b")));
        return sources.stream()
                .filter(file -> file.toString().endsWith("Test.java")
                        && !file.endsWith("ServerLanesTest.java")
                        && isMatch(uses, file))
                .toList();
    }

    private static boolean isMatch(Pattern uses, Path file) {
        try {
            final String source = Files.readString(file);
            return !source.contains(CRASH)
                    && uses.matcher(source)
                            .results()
                            .map(MatchResult::group)
                            .findAny()
                            .isPresent();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + file, e);
        }
    }
}
