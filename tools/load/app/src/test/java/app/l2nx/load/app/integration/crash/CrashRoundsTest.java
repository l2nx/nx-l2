/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The jobs of CI name the rounds: one that is missing there would never be played before main. */
class CrashRoundsTest {
    private static final Path WORKFLOW = Path.of("..", "..", "..", ".github", "workflows", "ci.yml");
    private static final Pattern ROUNDS = Pattern.compile("(?m)^ +round: \\[(.+)]$");
    private static final String PREFIX = "crash-";
    private static final String ALL = "crash-all";

    @Test
    void workflow_shouldHaveAJobForEachRound() throws IOException {
        final List<String> tested = Stream.of(CrashRunTest.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Test.class))
                .map(method -> method.getAnnotation(Tag.class).value())
                .filter(tag -> !tag.equals(ALL))
                .map(tag -> tag.substring(PREFIX.length()))
                .toList();

        final List<String> jobs = ROUNDS.matcher(Files.readString(WORKFLOW))
                .results()
                .flatMap(line -> Stream.of(line.group(1).split(", ")))
                .toList();

        assertThat(jobs).isNotEmpty().containsExactlyInAnyOrderElementsOf(tested);
    }
}
