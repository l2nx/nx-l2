/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CommandLineTest {
    @Nested
    class Parse {
        @Test
        void parse_shouldKeepTheRestAsTyped() {
            assertThat(CommandLine.parse(" shout  hello   world "))
                    .isEqualTo(new CommandLine("shout", "hello   world"));
        }

        @Test
        void parse_shouldGiveNoRest_whenOnlyANameIsSent() {
            assertThat(CommandLine.parse("menu ")).isEqualTo(new CommandLine("menu", null));
        }
    }

    @Property
    void parse_shouldGiveACommandOrNull_whateverIsSent(@ForAll String text) {
        final CommandLine actual = CommandLine.parse(text);

        if (text.isBlank()) {
            assertThat(actual).isNull();
            return;
        }
        assertThat(actual.name()).isNotBlank().doesNotContainAnyWhitespaces();
        assertThat(text).contains(actual.name());
        assertThat(actual.rest())
                .satisfiesAnyOf(
                        rest -> assertThat(rest).isNull(),
                        rest -> assertThat(rest).isNotBlank());
        assertThat(actual.arguments()).allSatisfy(word -> assertThat(word).isNotBlank());
        for (int i = 0; i <= actual.arguments().size(); i++) {
            actual.number(i);
        }
    }

    @Property
    void number_shouldReadEveryNumberBack(@ForAll("words") String name, @ForAll List<Integer> numbers) {
        final CommandLine actual = CommandLine.parse(
                name + " " + numbers.stream().map(String::valueOf).collect(Collectors.joining(" ")));

        assertThat(actual.name()).isEqualTo(name);
        for (int i = 0; i < numbers.size(); i++) {
            assertThat(actual.number(i)).hasValue(numbers.get(i));
        }
        assertThat(actual.number(numbers.size())).isEmpty();
    }

    @Property
    void number_shouldBeEmpty_whenTheArgumentIsNoNumber(@ForAll("words") String word) {
        assertThat(CommandLine.parse("name " + word).number(0)).isEmpty();
    }

    @Provide
    Arbitrary<String> words() {
        return Arbitraries.strings().alpha().ofMinLength(1).ofMaxLength(20);
    }
}
