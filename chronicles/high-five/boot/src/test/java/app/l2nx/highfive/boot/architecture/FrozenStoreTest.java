/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A refreeze takes every new violation into the store without a word, so the store has a ceiling. */
class FrozenStoreTest {
    /** Lower it with every violation that goes. */
    private static final int MOST_VIOLATIONS = 1061;

    @Test
    void frozenViolations_shouldOnlyShrink() throws IOException {
        final Path store = Path.of(System.getProperty("archunit.freeze.store.default.path"));
        long actual = 0;
        try (Stream<Path> files = Files.list(store)) {
            for (Path file :
                    files.filter(file -> !file.endsWith("stored.rules")).toList()) {
                actual += Files.readAllLines(file).stream()
                        .filter(line -> !line.isBlank())
                        .count();
            }
        }

        assertThat(actual).as("lines of the frozen violations").isPositive().isLessThanOrEqualTo(MOST_VIOLATIONS);
    }
}
