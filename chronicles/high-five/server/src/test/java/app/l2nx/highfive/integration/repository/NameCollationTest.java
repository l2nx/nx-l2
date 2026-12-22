/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.util.Names;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class NameCollationTest extends RepositoryTest {
    /** A name the database takes for an empty one stops every later save of its owner. */
    @Test
    void isPlain_shouldTakeNoLetter_theDatabaseDoesNotSee() {
        final String[] taken = IntStream.rangeClosed(1, Character.MAX_CODE_POINT)
                .mapToObj(Character::toString)
                .filter(Names::isPlain)
                .toArray(String[]::new);

        final List<String> actual = JDBC.sql(
                        "SELECT name FROM unnest(:names::text[]) AS name WHERE name COLLATE case_insensitive = ''")
                .param("names", taken)
                .query(String.class)
                .list();

        assertThat(taken).hasSizeGreaterThan(1_000);
        assertThat(actual).isEmpty();
    }
}
